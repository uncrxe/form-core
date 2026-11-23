import fs from 'node:fs';
import path from 'node:path';
import { JSDOM } from 'jsdom';
import React from 'react';
import {
  resetMigrationSessionFlagForTests,
  safeSetItem,
  CORRUPTED_RAW_PREFIX,
  PENDING_ROLLBACK_KEY,
  ROLLBACK_SNAPSHOT_KEY,
  ROLLBACK_SNAPSHOT_STAGING_KEY,
} from '../../services/migrations';
import { StorageService } from '../../services/storage';
import type { TestCaseResult } from './suite';

async function getReactDomHelpers() {
  const [{ createRoot }, { flushSync }] = await Promise.all([
    import('react-dom/client'),
    import('react-dom'),
  ]);
  return { createRoot, flushSync };
}

function collectNonTestSourceFiles(dir: string, acc: string[] = []): string[] {
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  for (const entry of entries) {
    if (entry.name === 'node_modules' || entry.name === 'dist') continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      if (entry.name === '__tests__' || entry.name === 'tests') continue;
      collectNonTestSourceFiles(full, acc);
    } else if (entry.isFile() && /\.(ts|tsx)$/.test(entry.name)) {
      acc.push(full);
    }
  }
  return acc;
}

type TokenKind =
  | 'Identifier'
  | 'Keyword'
  | 'StringLiteral'
  | 'NumberLiteral'
  | 'Punctuator';

interface ScannedToken {
  kind: TokenKind;
  value: string;
  line: number;
}

const REGEX_PRECEDING_KEYWORDS = new Set([
  'return',
  'throw',
  'case',
  'delete',
  'void',
  'typeof',
  'yield',
  'await',
  'instanceof',
  'in',
  'of',
  'new',
  'else',
  'do',
]);

const REGEX_PRECEDING_PUNCT = new Set([
  '(',
  '[',
  '{',
  ',',
  ';',
  ':',
  '?',
  '!',
  '~',
  '=',
  '===',
  '!==',
  '==',
  '!=',
  '<',
  '>',
  '<=',
  '>=',
  '+',
  '-',
  '*',
  '/',
  '%',
  '**',
  '&&',
  '||',
  '??',
  '&',
  '|',
  '^',
  '=>',
  '+=',
  '-=',
  '*=',
  '/=',
  '%=',
  '??=',
  '&&=',
  '||=',
  '...',
]);

const JSX_PRECEDING_KEYWORDS = new Set([
  'return',
  'throw',
  'case',
  'yield',
  'await',
  'else',
  'do',
]);

function isIdentStart(ch: string): boolean {
  return /[A-Za-z_$]/.test(ch);
}

function isIdentPart(ch: string): boolean {
  return /[A-Za-z0-9_$]/.test(ch);
}

function readEscapeChar(code: string, i: number): { ch: string; nextIdx: number } {
  if (i >= code.length) return { ch: '', nextIdx: i };
  const esc = code[i];
  if (esc === '\r' && code[i + 1] === '\n') return { ch: '', nextIdx: i + 2 };
  if (esc === '\n' || esc === '\r') return { ch: '', nextIdx: i + 1 };
  if (esc === 'n') return { ch: '\n', nextIdx: i + 1 };
  if (esc === 'r') return { ch: '\r', nextIdx: i + 1 };
  if (esc === 't') return { ch: '\t', nextIdx: i + 1 };
  if (esc === 'b') return { ch: '\b', nextIdx: i + 1 };
  if (esc === 'f') return { ch: '\f', nextIdx: i + 1 };
  if (esc === 'v') return { ch: '\v', nextIdx: i + 1 };
  if (esc === 'x' && /^[0-9a-fA-F]{2}/.test(code.slice(i + 1, i + 3))) {
    return {
      ch: String.fromCharCode(parseInt(code.slice(i + 1, i + 3), 16)),
      nextIdx: i + 3,
    };
  }
  if (esc === 'u') {
    if (code[i + 1] === '{') {
      const end = code.indexOf('}', i + 2);
      if (end !== -1) {
        const hex = code.slice(i + 2, end);
        if (/^[0-9a-fA-F]+$/.test(hex)) {
          return { ch: String.fromCodePoint(parseInt(hex, 16)), nextIdx: end + 1 };
        }
      }
    } else if (/^[0-9a-fA-F]{4}/.test(code.slice(i + 1, i + 5))) {
      return {
        ch: String.fromCharCode(parseInt(code.slice(i + 1, i + 5), 16)),
        nextIdx: i + 5,
      };
    }
  }
  return { ch: esc, nextIdx: i + 1 };
}

function canStartRegex(prev: ScannedToken | null): boolean {
  if (!prev) return true;
  if (prev.kind === 'Keyword') return REGEX_PRECEDING_KEYWORDS.has(prev.value);
  if (prev.kind === 'Punctuator') return REGEX_PRECEDING_PUNCT.has(prev.value);
  return false;
}

function canStartJsx(prev: ScannedToken | null): boolean {
  if (!prev) return true;
  if (prev.kind === 'Keyword') return JSX_PRECEDING_KEYWORDS.has(prev.value);
  if (prev.kind === 'Punctuator') {
    return (
      prev.value === '(' ||
      prev.value === '[' ||
      prev.value === '{' ||
      prev.value === ',' ||
      prev.value === ';' ||
      prev.value === ':' ||
      prev.value === '?' ||
      prev.value === '=>' ||
      prev.value === '&&' ||
      prev.value === '||' ||
      prev.value === '??' ||
      prev.value === '='
    );
  }
  return false;
}

const JS_KEYWORDS = new Set([
  'break',
  'case',
  'catch',
  'class',
  'const',
  'continue',
  'debugger',
  'default',
  'delete',
  'do',
  'else',
  'enum',
  'export',
  'extends',
  'false',
  'finally',
  'for',
  'function',
  'if',
  'import',
  'in',
  'instanceof',
  'new',
  'null',
  'return',
  'super',
  'switch',
  'this',
  'throw',
  'true',
  'try',
  'typeof',
  'var',
  'void',
  'while',
  'with',
  'yield',
  'await',
  'of',
]);

type ModeFrame =
  | { kind: 'ts_brace' }
  | { kind: 'template_expr' }
  | { kind: 'jsx_expr'; tagStack: string[] }
  | { kind: 'jsx_children'; tagStack: string[] };

function tokenizeTypeScriptOrTsx(code: string, isTsx: boolean): ScannedToken[] {
  const tokens: ScannedToken[] = [];
  const stack: ModeFrame[] = [];
  let line = 1;
  let i = 0;

  const lastToken = (): ScannedToken | null =>
    tokens.length > 0 ? tokens[tokens.length - 1] : null;

  const currentTop = (): ModeFrame | undefined =>
    stack.length > 0 ? stack[stack.length - 1] : undefined;

  const looksLikeJsxStartAt = (pos: number): boolean => {
    if (!isTsx || code[pos] !== '<') return false;
    if (code[pos + 1] === '>') return true; // JSX fragment <>
    if (!isIdentStart(code[pos + 1] || '')) return false;
    // Skip TS generic arrow syntax `<T,>(...)` or `<T extends ...>`
    let j = pos + 1;
    while (j < code.length && (isIdentPart(code[j]) || code[j] === '.')) j++;
    while (j < code.length && /\s/.test(code[j])) j++;
    if (code[j] === ',') return false;
    if (code.startsWith('extends', j) && !isIdentPart(code[j + 7] || '')) return false;
    return true;
  };

  const scanTemplateLiteral = (isContinuation: boolean) => {
    let val = '';
    if (!isContinuation) {
      i += 1; // skip opening `
    }
    let hasInterpolation = false;
    while (i < code.length) {
      const ch = code[i];
      if (ch === '`') {
        i += 1;
        if (!hasInterpolation && !isContinuation) {
          tokens.push({ kind: 'StringLiteral', value: val, line });
        }
        return;
      }
      if (ch === '$' && code[i + 1] === '{') {
        hasInterpolation = true;
        i += 2;
        tokens.push({ kind: 'Punctuator', value: '${', line });
        stack.push({ kind: 'template_expr' });
        return;
      }
      if (ch === '\\') {
        const startLine = line;
        if (code[i + 1] === '\r' && code[i + 2] === '\n') line += 1;
        else if (code[i + 1] === '\n') line += 1;
        const { ch: escCh, nextIdx } = readEscapeChar(code, i + 1);
        val += escCh;
        i = nextIdx;
        void startLine;
        continue;
      }
      if (ch === '\n') line += 1;
      val += ch;
      i += 1;
    }
  };

  const scanJsxOpenOrCloseTag = (tagStack: string[]) => {
    const tagLine = line;
    i += 1; // skip '<'
    if (code[i] === '/') {
      // Closing tag </Tag> or </>
      i += 1;
      while (i < code.length && /\s/.test(code[i])) {
        if (code[i] === '\n') line += 1;
        i += 1;
      }
      while (i < code.length && (isIdentPart(code[i]) || code[i] === '.')) i += 1;
      while (i < code.length && code[i] !== '>') {
        if (code[i] === '\n') line += 1;
        i += 1;
      }
      if (code[i] === '>') i += 1;
      tagStack.pop();
      if (tagStack.length === 0) {
        // Finished JSX root element; pop jsx_children if on top
        if (currentTop()?.kind === 'jsx_children') {
          stack.pop();
        }
      }
      tokens.push({ kind: 'Punctuator', value: ')', line: tagLine });
      return;
    }

    // Fragment <>
    if (code[i] === '>') {
      i += 1;
      tagStack.push('');
      if (currentTop()?.kind !== 'jsx_children') {
        stack.push({ kind: 'jsx_children', tagStack });
      }
      tokens.push({ kind: 'Punctuator', value: '(', line: tagLine });
      return;
    }

    // Opening tag <TagName ...>
    let tagName = '';
    while (i < code.length && (isIdentPart(code[i]) || code[i] === '.')) {
      tagName += code[i];
      i += 1;
    }

    // Scan attributes until `>` or `/>`
    while (i < code.length) {
      const ch = code[i];
      if (ch === '\n') {
        line += 1;
        i += 1;
        continue;
      }
      if (/\s/.test(ch)) {
        i += 1;
        continue;
      }
      if (ch === '/' && code[i + 1] === '>') {
        i += 2;
        if (tagStack.length === 0) {
          tokens.push({ kind: 'Punctuator', value: ')', line: tagLine });
        }
        return;
      }
      if (ch === '>') {
        i += 1;
        tagStack.push(tagName);
        if (currentTop()?.kind !== 'jsx_children') {
          stack.push({ kind: 'jsx_children', tagStack });
        }
        tokens.push({ kind: 'Punctuator', value: '(', line: tagLine });
        return;
      }
      if (ch === '{') {
        i += 1;
        tokens.push({ kind: 'Punctuator', value: '{', line });
        stack.push({ kind: 'jsx_expr', tagStack });
        return;
      }
      if (ch === '"' || ch === "'") {
        const quote = ch;
        i += 1;
        while (i < code.length && code[i] !== quote) {
          if (code[i] === '\n') line += 1;
          if (code[i] === '\\') i += 2;
          else i += 1;
        }
        if (code[i] === quote) i += 1;
        continue;
      }
      if (isIdentStart(ch)) {
        while (i < code.length && (isIdentPart(code[i]) || code[i] === '-')) i += 1;
        continue;
      }
      i += 1;
    }
  };

  while (i < code.length) {
    const top = currentTop();
    if (top?.kind === 'jsx_children') {
      const ch = code[i];
      if (ch === '<') {
        scanJsxOpenOrCloseTag(top.tagStack);
        continue;
      }
      if (ch === '{') {
        i += 1;
        tokens.push({ kind: 'Punctuator', value: '{', line });
        stack.push({ kind: 'jsx_expr', tagStack: top.tagStack });
        continue;
      }
      if (ch === '\n') line += 1;
      i += 1;
      continue;
    }

    const ch = code[i];
    if (ch === '\n') {
      line += 1;
      i += 1;
      continue;
    }
    if (/\s/.test(ch)) {
      i += 1;
      continue;
    }

    // Comments
    if (ch === '/' && code[i + 1] === '/') {
      i += 2;
      while (i < code.length && code[i] !== '\n') i += 1;
      continue;
    }
    if (ch === '/' && code[i + 1] === '*') {
      i += 2;
      while (i < code.length && !(code[i] === '*' && code[i + 1] === '/')) {
        if (code[i] === '\n') line += 1;
        i += 1;
      }
      i += 2;
      continue;
    }

    // Strings
    if (ch === "'" || ch === '"') {
      const quote = ch;
      const startLine = line;
      let val = '';
      i += 1;
      while (i < code.length && code[i] !== quote) {
        if (code[i] === '\\') {
          if (code[i + 1] === '\n') line += 1;
          else if (code[i + 1] === '\r' && code[i + 2] === '\n') line += 1;
          const { ch: escCh, nextIdx } = readEscapeChar(code, i + 1);
          val += escCh;
          i = nextIdx;
          continue;
        }
        if (code[i] === '\n') {
          line += 1;
          break;
        }
        val += code[i];
        i += 1;
      }
      if (code[i] === quote) i += 1;
      tokens.push({ kind: 'StringLiteral', value: val, line: startLine });
      continue;
    }

    // Template literal
    if (ch === '`') {
      scanTemplateLiteral(false);
      continue;
    }

    // Regex literal
    if (ch === '/' && canStartRegex(lastToken())) {
      const startLine = line;
      i += 1;
      let inClass = false;
      while (i < code.length) {
        const rc = code[i];
        if (rc === '\\') {
          i += 2;
          continue;
        }
        if (rc === '[') {
          inClass = true;
          i += 1;
          continue;
        }
        if (rc === ']' && inClass) {
          inClass = false;
          i += 1;
          continue;
        }
        if (rc === '/' && !inClass) {
          i += 1;
          break;
        }
        if (rc === '\n') break;
        i += 1;
      }
      while (i < code.length && /[a-zA-Z]/.test(code[i])) i += 1;
      tokens.push({ kind: 'StringLiteral', value: '/regex/', line: startLine });
      continue;
    }

    // JSX opening tag
    if (ch === '<' && canStartJsx(lastToken()) && looksLikeJsxStartAt(i)) {
      scanJsxOpenOrCloseTag([]);
      continue;
    }

    // Number literal
    if (/[0-9]/.test(ch) || (ch === '.' && /[0-9]/.test(code[i + 1] || ''))) {
      const start = i;
      while (i < code.length && /[0-9a-fA-FxXbBoOn_.]/.test(code[i])) i += 1;
      tokens.push({ kind: 'NumberLiteral', value: code.slice(start, i), line });
      continue;
    }

    // Identifier / Keyword
    if (isIdentStart(ch)) {
      const start = i;
      while (i < code.length && isIdentPart(code[i])) i += 1;
      const word = code.slice(start, i);
      tokens.push({
        kind: JS_KEYWORDS.has(word) ? 'Keyword' : 'Identifier',
        value: word,
        line,
      });
      continue;
    }

    // Braces handling for template_expr / jsx_expr / ts_brace
    if (ch === '{') {
      tokens.push({ kind: 'Punctuator', value: '{', line });
      stack.push({ kind: 'ts_brace' });
      i += 1;
      continue;
    }

    if (ch === '}') {
      const popped = stack.pop();
      tokens.push({ kind: 'Punctuator', value: '}', line });
      i += 1;
      if (popped?.kind === 'template_expr') {
        scanTemplateLiteral(true);
      } else if (popped?.kind === 'jsx_expr') {
        // Resumed inside JSX attribute list or JSX children; if we were in attributes (next isn't children), continue attribute scan until `>` or `/>`
        if (currentTop()?.kind !== 'jsx_children') {
          // Inside attributes of an opening tag: finish attributes of that opening tag
          const tagStack: string[] = [];
          while (i < code.length) {
            const ac = code[i];
            if (ac === '\n') {
              line += 1;
              i += 1;
              continue;
            }
            if (/\s/.test(ac)) {
              i += 1;
              continue;
            }
            if (ac === '/' && code[i + 1] === '>') {
              i += 2;
              break;
            }
            if (ac === '>') {
              i += 1;
              tagStack.push('tag');
              stack.push({ kind: 'jsx_children', tagStack });
              break;
            }
            if (ac === '{') {
              i += 1;
              tokens.push({ kind: 'Punctuator', value: '{', line });
              stack.push({ kind: 'jsx_expr', tagStack });
              break;
            }
            if (ac === '"' || ac === "'") {
              const q = ac;
              i += 1;
              while (i < code.length && code[i] !== q) {
                if (code[i] === '\n') line += 1;
                if (code[i] === '\\') i += 2;
                else i += 1;
              }
              if (code[i] === q) i += 1;
              continue;
            }
            i += 1;
          }
        }
      }
      continue;
    }

    // Multi-char punctuators
    const three = code.slice(i, i + 3);
    if (three === '===' || three === '!==' || three === '...' || three === '??=' || three === '&&=' || three === '||=') {
      tokens.push({ kind: 'Punctuator', value: three, line });
      i += 3;
      continue;
    }
    const two = code.slice(i, i + 2);
    if (
      two === '=>' ||
      two === '==' ||
      two === '!=' ||
      two === '<=' ||
      two === '>=' ||
      two === '&&' ||
      two === '||' ||
      two === '??' ||
      two === '?.' ||
      two === '++' ||
      two === '--' ||
      two === '+=' ||
      two === '-=' ||
      two === '*=' ||
      two === '/=' ||
      two === '%=' ||
      two === '**'
    ) {
      tokens.push({ kind: 'Punctuator', value: two, line });
      i += 2;
      continue;
    }

    tokens.push({ kind: 'Punctuator', value: ch, line });
    i += 1;
  }

  return tokens;
}

function tryEvalBracketStaticStrings(tokens: ScannedToken[], openBracketIdx: number): {
  closeIdx: number;
  evaluated: string | null;
  containedStringValues: string[];
} {
  let depth = 0;
  let i = openBracketIdx;
  const inner: ScannedToken[] = [];
  for (; i < tokens.length; i++) {
    if (tokens[i].kind === 'Punctuator' && tokens[i].value === '[') {
      depth += 1;
      if (depth === 1) continue;
    } else if (tokens[i].kind === 'Punctuator' && tokens[i].value === ']') {
      depth -= 1;
      if (depth === 0) break;
    }
    inner.push(tokens[i]);
  }

  const containedStringValues = inner
    .filter((t) => t.kind === 'StringLiteral')
    .map((t) => t.value);

  // Фильтруем скобки группировки, чтобы поймать ('local' + 'Storage')
  const unwrapped = inner.filter(
    (t) => !(t.kind === 'Punctuator' && (t.value === '(' || t.value === ')'))
  );

  let evaluated: string | null = null;
  if (unwrapped.length === 1 && unwrapped[0].kind === 'StringLiteral') {
    evaluated = unwrapped[0].value;
  } else if (unwrapped.length >= 3 && unwrapped.length % 2 === 1) {
    let ok = true;
    let acc = '';
    for (let k = 0; k < unwrapped.length; k++) {
      if (k % 2 === 0) {
        if (unwrapped[k].kind === 'StringLiteral') {
          acc += unwrapped[k].value;
        } else {
          ok = false;
          break;
        }
      } else if (!(unwrapped[k].kind === 'Punctuator' && unwrapped[k].value === '+')) {
        ok = false;
        break;
      }
    }
    if (ok) evaluated = acc;
  }

  return { closeIdx: i, evaluated, containedStringValues };
}

export interface GatewayScanResult {
  violations: string[];
  allowedGatewayLocations: string[];
}

export function findGatewayViolationsInSource(
  relPath: string,
  sourceText: string,
  isMigrationsFile: boolean
): GatewayScanResult {
  const isTsx = relPath.endsWith('.tsx');
  const tokens = tokenizeTypeScriptOrTsx(sourceText, isTsx);
  const violations: string[] = [];
  const allowedGatewayLocations = new Set<string>();
  const STORAGE_MUTATION_METHODS = new Set(['setItem', 'removeItem', 'clear']);

  let braceDepth = 0;
  let pendingTopFnName: string | null = null;
  let pendingFnParenDepth = 0;
  let pendingFnSawParens = false;
  let activeTopFnName: string | null = null;
  let activeTopFnDepth = -1;

  for (let i = 0; i < tokens.length; i++) {
    const t = tokens[i];
    const prev = i > 0 ? tokens[i - 1] : null;
    const next = i + 1 < tokens.length ? tokens[i + 1] : null;
    const next2 = i + 2 < tokens.length ? tokens[i + 2] : null;

    if (
      t.kind === 'Keyword' &&
      t.value === 'function' &&
      next?.kind === 'Identifier' &&
      braceDepth === 0
    ) {
      pendingTopFnName = next.value;
      pendingFnParenDepth = 0;
      pendingFnSawParens = false;
    }

    if (pendingTopFnName && braceDepth === 0) {
      if (t.kind === 'Punctuator' && t.value === '(') {
        pendingFnParenDepth += 1;
        pendingFnSawParens = true;
      } else if (t.kind === 'Punctuator' && t.value === ')') {
        pendingFnParenDepth = Math.max(0, pendingFnParenDepth - 1);
      } else if (t.kind === 'Punctuator' && t.value === ';' && pendingFnParenDepth === 0) {
        pendingTopFnName = null;
        pendingFnSawParens = false;
      }
    }

    if (t.kind === 'Punctuator' && t.value === '{') {
      if (
        braceDepth === 0 &&
        pendingTopFnName &&
        pendingFnSawParens &&
        pendingFnParenDepth === 0 &&
        !(
          prev?.kind === 'Punctuator' &&
          (prev.value === ':' ||
            prev.value === '|' ||
            prev.value === '&' ||
            prev.value === '=>' ||
            prev.value === '<' ||
            prev.value === ',' ||
            prev.value === '(' ||
            prev.value === '[')
        )
      ) {
        activeTopFnName = pendingTopFnName;
        activeTopFnDepth = 1;
        pendingTopFnName = null;
        pendingFnSawParens = false;
      }
      braceDepth += 1;
    } else if (t.kind === 'Punctuator' && t.value === '}') {
      braceDepth = Math.max(0, braceDepth - 1);
      if (braceDepth < activeTopFnDepth) {
        activeTopFnName = null;
        activeTopFnDepth = -1;
      }
    }

    // 1. Запрет любых идентификаторов localStorage / sessionStorage / getStorage
    if (t.kind === 'Identifier') {
      if (t.value === 'localStorage') {
        if (!(isMigrationsFile && activeTopFnName === 'getStorage')) {
          violations.push(`${relPath}:${t.line} — идентификатор localStorage запрещён вне getStorage()`);
        }
      } else if (t.value === 'sessionStorage') {
        violations.push(`${relPath}:${t.line} — идентификатор sessionStorage запрещён`);
      } else if (t.value === 'getStorage' && !isMigrationsFile) {
        violations.push(`${relPath}:${t.line} — импорт/вызов getStorage() запрещён вне migrations.ts`);
      }

      // Storage.prototype (точка)
      if (
        t.value === 'Storage' &&
        next?.kind === 'Punctuator' &&
        next.value === '.' &&
        next2?.kind === 'Identifier' &&
        next2.value === 'prototype'
      ) {
        violations.push(`${relPath}:${t.line} — обращение к Storage.prototype запрещено`);
      }

      // storage.setItem / storage.removeItem / storage.clear (точка)
      if (
        t.value === 'storage' &&
        !(prev?.kind === 'Punctuator' && prev.value === '.') &&
        next?.kind === 'Punctuator' &&
        next.value === '.' &&
        next2?.kind === 'Identifier' &&
        STORAGE_MUTATION_METHODS.has(next2.value)
      ) {
        if (isMigrationsFile) {
          if (
            (activeTopFnName === 'gatewayRawSet' && next2.value === 'setItem') ||
            (activeTopFnName === 'gatewayRawRemove' && next2.value === 'removeItem')
          ) {
            allowedGatewayLocations.add(`${relPath}:fn=${activeTopFnName}:${next2.value}`);
          } else {
            violations.push(
              `${relPath}:${t.line} — storage.${next2.value} разрешён только в gatewayRawSet/gatewayRawRemove`
            );
          }
        } else {
          violations.push(`${relPath}:${t.line} — обращение к storage.${next2.value} вне шлюза`);
        }
      }
    }

    // 2. Любой индексный/вычисляемый доступ вида [...['localStorage']], window['local' + 'Storage'], Storage['prototype'], storage['setItem']
    if (t.kind === 'Punctuator' && t.value === '[') {
      const bracketInfo = tryEvalBracketStaticStrings(tokens, i);
      const val = bracketInfo.evaluated;
      if (
        val === 'localStorage' ||
        val === 'sessionStorage' ||
        bracketInfo.containedStringValues.includes('localStorage') ||
        bracketInfo.containedStringValues.includes('sessionStorage')
      ) {
        violations.push(
          `${relPath}:${t.line} — индексный доступ к '${val || 'localStorage/sessionStorage'}' запрещён`
        );
      }
      if (
        (val === 'prototype' || bracketInfo.containedStringValues.includes('prototype')) &&
        prev?.kind === 'Identifier' &&
        prev.value === 'Storage'
      ) {
        violations.push(`${relPath}:${t.line} — обращение к Storage['prototype'] запрещено`);
      }
      if (
        val &&
        STORAGE_MUTATION_METHODS.has(val) &&
        prev?.kind === 'Identifier' &&
        (prev.value === 'storage' || prev.value === 'localStorage' || prev.value === 'sessionStorage')
      ) {
        violations.push(
          `${relPath}:${t.line} — индексный мутирующий доступ ${prev.value}['${val}'] запрещён`
        );
      }
    }
  }

  return {
    violations,
    allowedGatewayLocations: Array.from(allowedGatewayLocations),
  };
}

export function runGatewayRegressionCheck(projectRoot = process.cwd()): TestCaseResult {
  const name =
    'Регрессионная проверка AST: запрет localStorage/sessionStorage, Storage.prototype и алиасов вне migrations.ts';
  const group = 'Защита шлюза (Этап 3)';
  try {
    const srcDir = path.join(projectRoot, 'src');
    const files = collectNonTestSourceFiles(srcDir);
    const violations: string[] = [];
    const allowedGatewayLocations = new Set<string>();
    const migrationsPath = path.resolve(srcDir, 'services/migrations.ts');

    for (const file of files) {
      const resolved = path.resolve(file);
      const rel = path.relative(projectRoot, resolved).replace(/\\/g, '/');
      const raw = fs.readFileSync(resolved, 'utf8');
      const scan = findGatewayViolationsInSource(rel, raw, resolved === migrationsPath);
      violations.push(...scan.violations);
      for (const loc of scan.allowedGatewayLocations) {
        allowedGatewayLocations.add(loc);
      }
    }

    if (violations.length > 0) {
      throw new Error(`Нарушен единый шлюз записи:\n${violations.join('\n')}`);
    }
    if (allowedGatewayLocations.size !== 2) {
      throw new Error(
        `Ожидались ровно 2 точки низкоуровневого шлюза (gatewayRawSet + gatewayRawRemove), найдено: ${allowedGatewayLocations.size}`
      );
    }

    return {
      group,
      name,
      passed: true,
      details: `Проверено ${files.length} файлов по AST; разрешены только ${Array.from(allowedGatewayLocations).join(', ')}`,
    };
  } catch (err: any) {
    return {
      group,
      name,
      passed: false,
      details: err?.message || String(err),
    };
  }
}

export function runGatewayBypassDetectionTest(): TestCaseResult {
  const name = 'Защита шлюза: AST-проверка отлавливает алиасы, деструктуризацию, индексный доступ и Storage.prototype';
  const group = 'Защита шлюза (Этап 3)';
  try {
    const mustCatch: Array<{ label: string; code: string }> = [
      { label: 'алиас window.localStorage', code: `const s = window.localStorage; s.setItem('a', 'b');` },
      { label: 'деструктуризация из localStorage', code: `const { setItem } = localStorage; setItem('a', 'b');` },
      { label: 'деструктуризация localStorage из window', code: `const { localStorage: ls } = window; ls.setItem('a', 'b');` },
      { label: 'индексный вызов метода localStorage["setItem"]', code: `localStorage['setItem']('a', 'b');` },
      { label: 'Storage.prototype.setItem', code: `Storage.prototype.setItem.call({}, 'a', 'b');` },
      { label: "Storage['prototype'].removeItem", code: `Storage['prototype']['removeItem'].call({}, 'a');` },
      { label: "window['any']['localStorage']", code: `window['any']['localStorage'].setItem('a', 'b');` },
      { label: "globalThis[k]['localStorage']", code: `globalThis[k]['localStorage'].setItem('a', 'b');` },
      { label: "(globalThis as any)['local' + 'Storage']", code: `(globalThis as any)['local' + 'Storage'].clear();` },
      { label: 'sessionStorage через вычисляемую деструктуризацию', code: `const { ['sessionStorage']: ss } = globalThis; ss.setItem('a', 'b');` },
    ];

    for (const sample of mustCatch) {
      const res = findGatewayViolationsInSource('src/testSample.ts', sample.code, false);
      if (res.violations.length === 0) {
        throw new Error(`Обход шлюза "${sample.label}" не обнаружен проверкой!`);
      }
    }

    // Проверяем, что UI-текст и комментарии не дают ложных срабатываний
    const safeUiCode = `
      // В комментарии упоминается localStorage и sessionStorage
      export function Banner() {
        const hint = 'Данные сохранены в localStorage через StorageService';
        return <span>0. Сырой JSON в localStorage ({hint})</span>;
      }
    `;
    const safeRes = findGatewayViolationsInSource('src/SafeBanner.tsx', safeUiCode, false);
    if (safeRes.violations.length > 0) {
      throw new Error(`Ложное срабатывание на UI-строку/комментарий: ${safeRes.violations.join('; ')}`);
    }

    return {
      group,
      name,
      passed: true,
      details: `Все ${mustCatch.length} вариантов обхода шлюза пойманы; 0 ложных срабатываний на UI-строки`,
    };
  } catch (err: any) {
    return {
      group,
      name,
      passed: false,
      details: err?.message || String(err),
    };
  }
}

interface DomTestContext {
  dom: JSDOM;
  store: Map<string, string>;
  setRemoveErrorForKey: (key: string | null) => void;
  setSetErrorForKey: (key: string | null) => void;
  clipboardWrites: string[];
  cleanup: () => void;
}

const sharedPendingRafTimers = new Set<ReturnType<typeof setTimeout>>();

function clearSharedPendingRafTimers() {
  for (const id of sharedPendingRafTimers) {
    clearTimeout(id);
  }
  sharedPendingRafTimers.clear();
}

function setupReactDomTestEnv(): DomTestContext {
  const savedProps = new Map<string, PropertyDescriptor | undefined>();
  const setGlobalProp = (key: string, value: any) => {
    if (!savedProps.has(key)) {
      savedProps.set(key, Object.getOwnPropertyDescriptor(globalThis, key));
    }
    Object.defineProperty(globalThis, key, {
      configurable: true,
      writable: true,
      value,
    });
  };

  const dom = new JSDOM('<!doctype html><html><body><div id="root"></div></body></html>', {
    url: 'http://localhost:3000/',
  });

  const store = new Map<string, string>();
  let failRemoveKey: string | null = null;
  let failSetKey: string | null = null;
  const clipboardWrites: string[] = [];

  const memoryStorage: Storage = {
    get length() {
      return store.size;
    },
    clear() {
      store.clear();
    },
    getItem(k: string) {
      return store.has(k) ? store.get(k)! : null;
    },
    key(i: number) {
      return Array.from(store.keys())[i] ?? null;
    },
    removeItem(k: string) {
      if (failRemoveKey === k) {
        const err: any = new Error(`Simulated removeItem failure on ${k}`);
        err.name = 'QuotaExceededError';
        err.code = 22;
        throw err;
      }
      store.delete(k);
    },
    setItem(k: string, v: string) {
      if (failSetKey === k) {
        const err: any = new Error(`Simulated setItem failure on ${k}`);
        err.name = 'QuotaExceededError';
        err.code = 22;
        throw err;
      }
      store.set(k, String(v));
    },
  };

  if (!dom.window.HTMLElement.prototype.scrollTo) {
    dom.window.HTMLElement.prototype.scrollTo = () => {};
  }
  if (!dom.window.Element.prototype.scrollIntoView) {
    dom.window.Element.prototype.scrollIntoView = () => {};
  }

  const MockMatchMedia = () => ({
    matches: false,
    media: '(prefers-reduced-motion: reduce)',
    onchange: null,
    addListener: () => {},
    removeListener: () => {},
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => false,
  });

  class MockResizeObserver {
    observe() {}
    unobserve() {}
    disconnect() {}
  }

  class MockIntersectionObserver {
    observe() {}
    unobserve() {}
    disconnect() {}
  }

  class MockImage {
    crossOrigin = '';
    onload: (() => void) | null = null;
    onerror: (() => void) | null = null;
    private _src = '';
    get src() {
      return this._src;
    }
    set src(val: string) {
      this._src = val;
    }
  }

  Object.defineProperty(dom.window.navigator, 'clipboard', {
    configurable: true,
    value: {
      writeText: async (text: string) => {
        clipboardWrites.push(text);
      },
    },
  });

  setGlobalProp('window', dom.window);
  setGlobalProp('document', dom.window.document);
  setGlobalProp('HTMLElement', dom.window.HTMLElement);
  setGlobalProp('Element', dom.window.Element);
  setGlobalProp('Node', dom.window.Node);
  setGlobalProp('Event', dom.window.Event);
  setGlobalProp('PopStateEvent', dom.window.PopStateEvent);
  setGlobalProp('HashChangeEvent', dom.window.HashChangeEvent);
  setGlobalProp('localStorage', memoryStorage);
  setGlobalProp('matchMedia', MockMatchMedia);
  setGlobalProp('ResizeObserver', MockResizeObserver);
  setGlobalProp('IntersectionObserver', MockIntersectionObserver);
  setGlobalProp('Image', MockImage);
  setGlobalProp('requestAnimationFrame', (cb: FrameRequestCallback) => {
    const id = setTimeout(() => {
      sharedPendingRafTimers.delete(id);
      if (typeof (globalThis as any).document === 'undefined') return;
      cb(Date.now());
    }, 0);
    sharedPendingRafTimers.add(id);
    return id;
  });
  setGlobalProp('cancelAnimationFrame', (id: any) => {
    sharedPendingRafTimers.delete(id);
    clearTimeout(id);
  });
  (dom.window as any).matchMedia = MockMatchMedia;
  (dom.window as any).ResizeObserver = MockResizeObserver;
  (dom.window as any).IntersectionObserver = MockIntersectionObserver;
  (dom.window as any).Image = MockImage;
  (dom.window as any).requestAnimationFrame = (globalThis as any).requestAnimationFrame;
  (dom.window as any).cancelAnimationFrame = (globalThis as any).cancelAnimationFrame;

  return {
    dom,
    store,
    clipboardWrites,
    setRemoveErrorForKey: (k) => {
      failRemoveKey = k;
    },
    setSetErrorForKey: (k) => {
      failSetKey = k;
    },
    cleanup: () => {
      clearSharedPendingRafTimers();
      resetMigrationSessionFlagForTests();
      dom.window.close();
      for (const [key, desc] of savedProps.entries()) {
        if (desc === undefined) {
          delete (globalThis as any)[key];
        } else {
          Object.defineProperty(globalThis, key, desc);
        }
      }
    },
  };
}

export async function runAppHooksRegressionCheck(): Promise<TestCaseResult> {
  const name = 'React App: переключение isProbeMode между рендерами не нарушает порядок/число хуков';
  const group = 'React Hooks (Этап 6)';

  const originalConsoleError = console.error;
  const consoleErrors: string[] = [];
  const ctx = setupReactDomTestEnv();

  try {
    console.error = (...args: any[]) => {
      const text = args.map((a) => (typeof a === 'string' ? a : String(a?.message || a))).join(' ');
      consoleErrors.push(text);
    };

    resetMigrationSessionFlagForTests();
    const [{ createRoot, flushSync }, { default: App }] = await Promise.all([
      getReactDomHelpers(),
      import('../../App'),
    ]);

    const container = ctx.dom.window.document.getElementById('root')!;
    const root = createRoot(container);

    const toggleTo = (hash: string) => {
      ctx.dom.window.location.hash = hash;
      flushSync(() => {
        ctx.dom.window.dispatchEvent(new ctx.dom.window.HashChangeEvent('hashchange'));
      });
    };

    // Рендер 1: основной режим (isProbeMode = false)
    flushSync(() => {
      root.render(React.createElement(App));
    });
    if (container.innerHTML.includes('Этап 1: Пиксельные маски')) {
      throw new Error('Ожидался основной интерфейс при пустом hash');
    }

    // Рендер 2: переключение в probe-режим (isProbeMode = true)
    toggleTo('#probe=regions');
    if (!container.innerHTML.includes('Этап 1: Пиксельные маски')) {
      throw new Error('Ожидался рендер RegionProbePage после #probe=regions');
    }

    // Рендер 3: возврат в основной режим (isProbeMode = false)
    toggleTo('');
    if (container.innerHTML.includes('Этап 1: Пиксельные маски')) {
      throw new Error('Ожидался возврат к MainAppContent после очистки hash');
    }

    // Рендер 4: повторное включение probe-режима
    toggleTo('#probe=regions');
    if (!container.innerHTML.includes('Этап 1: Пиксельные маски')) {
      throw new Error('Повторное переключение в RegionProbePage не сработало');
    }

    // Рендер 5: финальный возврат в основной режим
    toggleTo('');

    flushSync(() => {
      root.unmount();
    });

    const hookErrors = consoleErrors.filter(
      (msg) =>
        msg.toLowerCase().includes('hook') ||
        msg.toLowerCase().includes('rendered fewer') ||
        msg.toLowerCase().includes('rendered more')
    );
    if (hookErrors.length > 0) {
      throw new Error(`Обнаружены ошибки React hooks: ${hookErrors.join(' | ')}`);
    }

    return {
      group,
      name,
      passed: true,
      details: '5 последовательных рендеров (false -> true -> false -> true -> false) без ошибок хуков',
    };
  } catch (err: any) {
    return {
      group,
      name,
      passed: false,
      details: err?.message || String(err),
    };
  } finally {
    await new Promise((r) => setTimeout(r, 20));
    console.error = originalConsoleError;
    ctx.cleanup();
  }
}

export async function runStartupAndRecoveryScreenUiTests(): Promise<TestCaseResult> {
  const name =
    'UI восстановления: автостарт pending, экран блокировки при сбое/unknown, сырой экспорт и 2-шаговый сброс';
  const group = 'Восстановление в UI (Этап 7)';

  const originalConsoleError = console.error;
  try {
    console.error = () => {};

    const findButton = (container: HTMLElement, text: string): HTMLButtonElement | undefined =>
      Array.from(container.querySelectorAll('button')).find((b) =>
        (b.textContent || '').includes(text)
      );

    // Сценарий A: pending при старте -> автовосстановление успешно -> запускается MainAppContent
    {
      const ctx = setupReactDomTestEnv();
      const [{ createRoot, flushSync }, { default: App }] = await Promise.all([
        getReactDomHelpers(),
        import('../../App'),
      ]);
      try {
        ctx.store.set('form_schema_version_v1', '11');
        StorageService.updateProfile({ name: 'Атлет Авто', age: 29 });
        const origProfile = ctx.store.get('form_user_profile')!;

        // Создаём реальный pending откат
        ctx.setSetErrorForKey('form_workout_programs');
        const failImp = StorageService.importBackupJsonWithResult(
          JSON.stringify({
            profile: { name: 'Сломанный', age: 88 },
            programs: [{ id: 'p_1', name: 'П', description: '', goal: 'Сила', daysPerWeek: 3, workouts: [] }],
          })
        );
        // Форсируем pending так, чтобы старт застал незавершённый маркер
        ctx.setSetErrorForKey(null);
        if (failImp.ok) {
          throw new Error('Ожидался отказ импорта для подготовки теста');
        }
        // Повторно создаём кейс с незавершённым откатом профиля
        ctx.store.set('form_schema_version_v1', '11');
        ctx.store.set('form_user_profile', origProfile);
        ctx.setRemoveErrorForKey(PENDING_ROLLBACK_KEY);
        StorageService.importBackupJsonWithResult(
          JSON.stringify({
            profile: { name: 'Сбой', age: 40 },
          })
        );
        ctx.setRemoveErrorForKey(null);
        resetMigrationSessionFlagForTests();

        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRoot(container);
        flushSync(() => {
          root.render(React.createElement(App));
        });

        if (container.querySelector('[role="dialog"]')) {
          throw new Error('При успешном автовосстановлении экран блокировки не должен появляться');
        }
        if (ctx.store.get(PENDING_ROLLBACK_KEY) !== undefined) {
          throw new Error('После успешного автовосстановления PENDING_ROLLBACK_KEY должен очиститься');
        }
        if (ctx.store.get('form_user_profile') !== origProfile) {
          throw new Error('После автовосстановления профиль должен остаться исходным');
        }
        flushSync(() => root.unmount());
        await new Promise((r) => setTimeout(r, 20));
      } finally {
        ctx.cleanup();
      }
    }

    // Сценарий B: pending при старте падает -> экран блокировки с «Повторить восстановление», затем успешный повтор -> MainAppContent
    {
      const ctx = setupReactDomTestEnv();
      const [{ createRoot, flushSync }, { default: App }] = await Promise.all([
        getReactDomHelpers(),
        import('../../App'),
      ]);
      try {
        ctx.store.set('form_schema_version_v1', '11');
        StorageService.updateProfile({ name: 'Атлет Повтор', age: 31 });
        const origProfile = ctx.store.get('form_user_profile')!;

        ctx.setRemoveErrorForKey(PENDING_ROLLBACK_KEY);
        StorageService.importBackupJsonWithResult(
          JSON.stringify({
            profile: { name: 'Временный', age: 41 },
          })
        );
        // Оставляем отказ удаления PENDING_ROLLBACK_KEY на старте -> автовосстановление должно провалиться
        resetMigrationSessionFlagForTests();

        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRoot(container);
        flushSync(() => {
          root.render(React.createElement(App));
        });

        const retryBtn = findButton(container, 'Повторить восстановление');
        if (!retryBtn) {
          throw new Error('При неудачном автовосстановлении pending обязана быть кнопка «Повторить восстановление»');
        }
        if (safeSetItem('form_app_settings_v1', '{"weightUnit":"lbs"}').ok) {
          throw new Error('Пока отображается экран pending, обычная запись обязана быть заблокирована');
        }

        // Устраняем сбой и жмём «Повторить восстановление»
        ctx.setRemoveErrorForKey(null);
        flushSync(() => {
          retryBtn.click();
        });

        if (container.querySelector('[role="dialog"]')) {
          throw new Error('После успешного ручного повтора экран блокировки должен закрыться');
        }
        if (ctx.store.get('form_user_profile') !== origProfile) {
          throw new Error('Профиль должен восстановиться полностью');
        }
        if (!safeSetItem('form_app_settings_v1', JSON.stringify({ weightUnit: 'kg' })).ok) {
          throw new Error('После восстановления обычная запись обязана снова работать');
        }
        flushSync(() => root.unmount());
        await new Promise((r) => setTimeout(r, 20));
      } finally {
        ctx.cleanup();
      }
    }

    // Сценарий C: unknown -> нет кнопки Повторить, сырой экспорт с битыми ключами, 2-шаговый сброс ТОЛЬКО служебных ключей
    {
      const ctx = setupReactDomTestEnv();
      const [{ createRoot, flushSync }, { default: App }] = await Promise.all([
        getReactDomHelpers(),
        import('../../App'),
      ]);
      try {
        ctx.store.set('form_schema_version_v1', '11');
        const userRaw = JSON.stringify({ name: 'Неприкосновенный Атлет', age: 34 });
        const workoutsCorruptRaw = '{corrupt_workouts_data';
        const quarantineRaw = '{corrupt_workouts_data';
        const brokenPending = '{corrupted_pending_json_verbatim';
        const prevSnapshot = '{"prev":"snap"}';

        ctx.store.set('form_user_profile', userRaw);
        ctx.store.set('form_workout_sessions', workoutsCorruptRaw);
        ctx.store.set(`${CORRUPTED_RAW_PREFIX}form_workout_sessions`, quarantineRaw);
        ctx.store.set(PENDING_ROLLBACK_KEY, brokenPending);
        ctx.store.set(ROLLBACK_SNAPSHOT_KEY, prevSnapshot);
        resetMigrationSessionFlagForTests();

        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRoot(container);
        flushSync(() => {
          root.render(React.createElement(App));
        });

        if (!container.querySelector('[role="dialog"]')) {
          throw new Error('При unknown обязан отображаться экран блокировки');
        }
        if (findButton(container, 'Повторить восстановление')) {
          throw new Error('В состоянии unknown кнопка «Повторить восстановление» должна быть недоступна');
        }
        const resetBtnDisabled = findButton(container, 'Сбросить состояние восстановления');
        if (!resetBtnDisabled || !resetBtnDisabled.disabled) {
          throw new Error('До сохранения/копирования копии кнопка сброса должна быть отключена');
        }
        if (safeSetItem('form_app_settings_v1', '{"weightUnit":"lbs"}').ok) {
          throw new Error('В состоянии unknown до сброса обычная запись заблокирована');
        }

        // Жмём «Сохранить копию данных»
        const saveCopyBtn = findButton(container, 'Сохранить копию данных');
        if (!saveCopyBtn) {
          throw new Error('Отсутствует кнопка «Сохранить копию данных»');
        }
        flushSync(() => {
          saveCopyBtn.click();
        });

        const textarea = container.querySelector('textarea') as HTMLTextAreaElement | null;
        if (!textarea) {
          throw new Error('После «Сохранить копию данных» обязан появиться textarea с сырым JSON для WebView');
        }
        const parsedDump = JSON.parse(textarea.value);
        if (
          parsedDump.rawKeys[PENDING_ROLLBACK_KEY] !== brokenPending ||
          parsedDump.rawKeys['form_workout_sessions'] !== workoutsCorruptRaw ||
          parsedDump.rawKeys['form_user_profile'] !== userRaw
        ) {
          throw new Error('Сырой дамп не содержит дословные пользовательские и повреждённые ключи');
        }

        const copyBtn = findButton(container, 'Копировать');
        if (!copyBtn) {
          throw new Error('Отсутствует кнопка «Копировать»');
        }
        await Promise.resolve(flushSync(() => {
          copyBtn.click();
        }));
        await new Promise((r) => setTimeout(r, 10));

        // Шаг 1 сброса
        const resetBtnEnabled = findButton(container, 'Сбросить состояние восстановления');
        if (!resetBtnEnabled || resetBtnEnabled.disabled) {
          throw new Error('После сохранения/копирования копии кнопка сброса должна стать активной');
        }
        flushSync(() => {
          resetBtnEnabled.click();
        });
        const step1Continue = findButton(container, 'Продолжить к подтверждению');
        if (!step1Continue) {
          throw new Error('Не показан шаг 1 предупреждения перед сбросом');
        }

        // До подтверждения шага 2 служебный маркер и блокировка ещё активны
        if (ctx.store.get(PENDING_ROLLBACK_KEY) !== brokenPending) {
          throw new Error('После шага 1 служебный ключ не должен быть удалён');
        }
        if (safeSetItem('form_app_settings_v1', '{"weightUnit":"lbs"}').ok) {
          throw new Error('До завершения 2-го шага запись должна оставаться заблокированной');
        }

        flushSync(() => {
          step1Continue.click();
        });

        // Шаг 2 сброса
        const confirmBtn = findButton(container, 'Подтвердить сброс');
        const checkbox = container.querySelector('input[type="checkbox"]') as HTMLInputElement | null;
        if (!confirmBtn || !confirmBtn.disabled || !checkbox) {
          throw new Error('На шаге 2 кнопка подтверждения должна требовать отметку чекбокса');
        }
        flushSync(() => {
          checkbox.click();
        });
        flushSync(() => {
          confirmBtn.click();
        });

        // После подтверждения: экран закрылся, ТОЛЬКО служебные ключи удалены, пользовательские нетронуты
        if (container.querySelector('[role="dialog"]')) {
          throw new Error('После сброса экран блокировки должен закрыться');
        }
        if (
          ctx.store.get(PENDING_ROLLBACK_KEY) !== undefined ||
          ctx.store.get(ROLLBACK_SNAPSHOT_KEY) !== undefined ||
          ctx.store.get(ROLLBACK_SNAPSHOT_STAGING_KEY) !== undefined
        ) {
          throw new Error('После сброса служебные ключи восстановления должны быть удалены');
        }
        if (
          ctx.store.get('form_user_profile') !== userRaw ||
          ctx.store.get('form_workout_sessions') !== workoutsCorruptRaw ||
          ctx.store.get(`${CORRUPTED_RAW_PREFIX}form_workout_sessions`) !== quarantineRaw
        ) {
          throw new Error('Пользовательские данные и карантин обязаны остаться полностью нетронутыми после сброса');
        }
        if (!safeSetItem('form_app_settings_v1', JSON.stringify({ weightUnit: 'kg' })).ok) {
          throw new Error('После сброса обычная запись обязана снова работать');
        }

        flushSync(() => root.unmount());
        await new Promise((r) => setTimeout(r, 35));
      } finally {
        ctx.cleanup();
      }
    }

    return {
      group,
      name,
      passed: true,
      details: 'Проверены: автозапуск pending, отказ+ручной повтор pending, unknown без кнопки повтора, WebView-копирование и 2-шаговый сброс',
    };
  } catch (err: any) {
    return {
      group,
      name,
      passed: false,
      details: err?.message || String(err),
    };
  } finally {
    console.error = originalConsoleError;
  }
}

export async function runSafetyGuardUiIntegrationTests(): Promise<TestCaseResult> {
  const name =
    'UI Safety Guard (CR-001/CR-002/CR-003): каталог (раскрытая карточка), редактор targetWeight, устаревшая программа и запрет подтверждения при вето';
  const group = 'Safety Guard UI (QA-040)';

  const originalConsoleError = console.error;
  let prevSkipAnimations: boolean | undefined;
  try {
    console.error = () => {};
    const envInit = setupReactDomTestEnv();
    let ExerciseLibraryView: any;
    let ProgramEditorModal: any;
    let ActiveWorkoutModal: any;
    let AppComponent: any;
    let createRootFn: any;
    let flushSyncFn: any;
    let MotionGlobalConfigRef: any;
    try {
      const [{ createRoot, flushSync }, fm] = await Promise.all([
        getReactDomHelpers(),
        import('framer-motion'),
      ]);
      createRootFn = createRoot;
      flushSyncFn = flushSync;
      MotionGlobalConfigRef = fm.MotionGlobalConfig;
      prevSkipAnimations = MotionGlobalConfigRef.skipAnimations;
      MotionGlobalConfigRef.skipAnimations = true;

      [
        { ExerciseLibraryView },
        { ProgramEditorModal },
        { ActiveWorkoutModal },
        { default: AppComponent },
      ] = await Promise.all([
        import('../../components/ExerciseLibraryView'),
        import('../../components/ProgramEditorModal'),
        import('../../components/ActiveWorkoutModal'),
        import('../../App'),
      ]);
    } finally {
      await new Promise((r) => setTimeout(r, 20));
      envInit.cleanup();
    }
    const { formatLocalIsoDate } = await import('../dateUtils');
    const { HEALTH_RESTRICTION_PRESETS } = await import('../safetyGuard');

    const findButton = (container: HTMLElement, text: string): HTMLButtonElement | undefined =>
      Array.from(container.querySelectorAll('button')).find((b) =>
        (b.textContent || '').includes(text)
      );

    // 1. CR-001: Выбор заблокированного упражнения через раскрытую карточку ("Использовать это упражнение") и альтернативные кнопки невозможен
    {
      const ctx = setupReactDomTestEnv();
      const container = ctx.dom.window.document.getElementById('root')!;
      const root = createRootFn(container);
      let scenarioErr: unknown = null;
      try {
        ctx.store.set('form_schema_version_v1', '11');
        StorageService.updateProfile({ age: 28, weightKg: 80 });
        StorageService.saveUserParameters({
          goal: 'Сила',
          level: 'Средний',
          location: 'В зале',
          daysPerWeek: 3,
          durationMinutes: 60,
          availableDays: ['Пн', 'Ср', 'Пт'],
          preferredMuscles: ['chest', 'quads'],
          excludedExercises: ['Приседания со штангой'],
          healthRestrictions: [HEALTH_RESTRICTION_PRESETS.NO_AXIAL_SPINE_LOAD],
          notes: '',
        });

        let selectedNames: string[] = [];

        flushSyncFn(() => {
          root.render(
            React.createElement(ExerciseLibraryView, {
              selectionMode: true,
              onSelectExercise: (ex: any) => {
                selectedNames.push(ex.name);
              },
            })
          );
        });

        // Фильтруем заблокированное упражнение через поиск
        const searchInput = container.querySelector('input[type="text"]') as HTMLInputElement;
        const setNativeVal = Object.getOwnPropertyDescriptor(
          ctx.dom.window.HTMLInputElement.prototype,
          'value'
        )!.set!;

        setNativeVal.call(searchInput, 'Приседания со штангой');
        flushSyncFn(() => {
          searchInput.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
        });

        // Находим карточку «Приседания со штангой» и раскрываем её
        const titleEl = Array.from(container.querySelectorAll('h3')).find((h) =>
          (h.textContent || '').includes('Приседания со штангой')
        );
        if (!titleEl) {
          throw new Error('Карточка «Приседания со штангой» не найдена в ExerciseLibraryView');
        }

        // Проверяем верхнюю кнопку «Ограничено» (disabled)
        const topBlockedBtn = findButton(container, 'Ограничено');
        if (!topBlockedBtn || !topBlockedBtn.disabled) {
          throw new Error('Верхняя кнопка выбора заблокированного упражнения обязана быть disabled');
        }

        // Раскрываем карточку кликом
        flushSyncFn(() => {
          titleEl.click();
        });

        const expandedAlerts = Array.from(container.querySelectorAll('[role="alert"]'));
        if (expandedAlerts.length === 0) {
          throw new Error('В раскрытой карточке заблокированного упражнения должен отображаться reason (role=alert)');
        }

        const useBtn = Array.from(container.querySelectorAll('button')).find((b) =>
          (b.textContent || '').includes('Ограничено Safety Guard') ||
          (b.textContent || '').includes('Использовать это упражнение')
        );
        if (!useBtn || !useBtn.disabled) {
          throw new Error('Кнопка «Использовать это упражнение» внутри раскрытой карточки обязана быть disabled при блокировке');
        }

        // Пробуем кликнуть (включая симуляцию обхода атрибута disabled в DOM)
        useBtn.disabled = false;
        flushSyncFn(() => {
          useBtn.click();
        });
        if (selectedNames.length !== 0) {
          throw new Error(`Заблокированное упражнение выбрано в обход Safety Guard: ${selectedNames.join(', ')}`);
        }

        // Проверяем, что безопасное упражнение («Отжимания классические») выбирается без ложной блокировки
        setNativeVal.call(searchInput, 'Отжимания классические');
        flushSyncFn(() => {
          searchInput.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
        });

        const safeTitle = Array.from(container.querySelectorAll('h3')).find((h) =>
          (h.textContent || '').trim() === 'Отжимания классические'
        );
        if (!safeTitle) {
          throw new Error('Безопасное упражнение «Отжимания классические» не найдено');
        }
        flushSyncFn(() => {
          safeTitle.click();
        });
        const safeUseBtn = findButton(container, 'Использовать это упражнение');
        if (!safeUseBtn || safeUseBtn.disabled) {
          throw new Error('Кнопка «Использовать это упражнение» для безопасного упражнения должна быть активна');
        }
        flushSyncFn(() => {
          safeUseBtn.click();
        });
        const afterSafeSelection = [...selectedNames];
        if (afterSafeSelection.length !== 1 || afterSafeSelection[0] !== 'Отжимания классические') {
          throw new Error('Безопасное упражнение должно выбираться нормально без ложных блокировок');
        }
      } catch (err) {
        scenarioErr = err;
      } finally {
        try {
          flushSyncFn(() => root.unmount());
        } catch {
          // ignore unmount failures
        }
        await new Promise((r) => setTimeout(r, 40));
        ctx.cleanup();
      }
      if (scenarioErr) throw scenarioErr;
    }

    // 2. CR-003 (UI): Попытка сохранения программы с недопустимым targetWeight в ProgramEditorModal
    {
      const ctx = setupReactDomTestEnv();
      const container = ctx.dom.window.document.getElementById('root')!;
      const root = createRootFn(container);
      let scenarioErr: unknown = null;
      try {
        ctx.store.set('form_schema_version_v1', '11');
        const todayIso = formatLocalIsoDate(new Date());
        StorageService.updateProfile({ age: 29, weightKg: 80 });
        StorageService.saveWorkoutSession({
          id: 'w_pe_prev',
          name: 'Жим',
          date: todayIso,
          startTime: '12:00',
          durationMinutes: 30,
          totalVolumeKg: 600,
          completedSets: 1,
          status: 'completed',
          exercises: [
            {
              id: 'e1',
              exerciseId: 'barbell_bench_press_flat',
              name: 'Жим штанги лёжа',
              targetMuscle: 'chest',
              isBodyweight: false,
              restSeconds: 90,
              sets: [{ setNumber: 1, weightKg: 60, reps: 10, completed: true }],
            },
          ],
        });

        let savedPrograms: any[] = [];
        const initialProgram = {
          id: 'prog_test_cr003',
          name: 'Тест программа',
          description: '',
          goal: 'Сила',
          daysPerWeek: 3,
          isCustom: true,
          workouts: [
            {
              id: 'day_1',
              dayName: 'День груди',
              exercises: [
                {
                  exerciseId: 'barbell_bench_press_flat',
                  name: 'Жим штанги лёжа',
                  targetMuscle: 'chest' as const,
                  isBodyweight: false,
                  sets: 3,
                  reps: 8,
                  targetWeight: 120,
                  restSeconds: 90,
                },
              ],
            },
          ],
        };

        flushSyncFn(() => {
          root.render(
            React.createElement(ProgramEditorModal, {
              initialProgram: initialProgram as any,
              onSave: (p: any) => savedPrograms.push(p),
              onClose: () => {},
            })
          );
        });

        const formEl = container.querySelector('form')!;
        flushSyncFn(() => {
          formEl.dispatchEvent(new ctx.dom.window.Event('submit', { bubbles: true, cancelable: true }));
        });

        if (savedPrograms.length !== 0) {
          throw new Error('ProgramEditorModal не должен сохранять программу с недопустимым targetWeight 120 кг');
        }
        if (!container.querySelector('[role="alert"]')) {
          throw new Error('При попытке сохранить программу с недопустимым targetWeight должно выводиться предупреждение Safety Guard');
        }

        // Меняем вес на допустимый 62.5 кг -> сохранение проходит!
        const weightInputs = Array.from(container.querySelectorAll('input[type="number"]')) as HTMLInputElement[];
        const targetWeightInput = weightInputs.find((inp) => inp.step === '0.5');
        if (!targetWeightInput) {
          throw new Error('Поле ввода targetWeight не найдено в ProgramEditorModal');
        }
        const setNativeVal = Object.getOwnPropertyDescriptor(
          ctx.dom.window.HTMLInputElement.prototype,
          'value'
        )!.set!;
        setNativeVal.call(targetWeightInput, '62.5');
        flushSyncFn(() => {
          targetWeightInput.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
        });

        flushSyncFn(() => {
          formEl.dispatchEvent(new ctx.dom.window.Event('submit', { bubbles: true, cancelable: true }));
        });

        const savedCount = [...savedPrograms].length;
        if (savedCount !== 1) {
          throw new Error('После исправления targetWeight на безопасные 62.5 кг программа обязана сохраняться');
        }
      } catch (err) {
        scenarioErr = err;
      } finally {
        try {
          flushSyncFn(() => root.unmount());
        } catch {
          // ignore unmount failures
        }
        await new Promise((r) => setTimeout(r, 40));
        ctx.cleanup();
      }
      if (scenarioErr) throw scenarioErr;
    }

    // 3. UI (ActiveWorkoutModal): Попытка подтвердить скачок веса при активном жёстком запрете (боль появилась перед подтверждением)
    {
      const ctx = setupReactDomTestEnv();
      const container = ctx.dom.window.document.getElementById('root')!;
      const root = createRootFn(container);
      let scenarioErr: unknown = null;
      try {
        ctx.store.set('form_schema_version_v1', '11');
        const now = new Date();
        const todayIso = formatLocalIsoDate(now);
        StorageService.updateProfile({ age: 29, weightKg: 80 });
        StorageService.saveWorkoutSession({
          id: 'w_awm_prev',
          name: 'Жим',
          date: todayIso,
          startTime: '11:00',
          durationMinutes: 30,
          totalVolumeKg: 800,
          completedSets: 1,
          status: 'completed',
          exercises: [
            {
              id: 'e1',
              exerciseId: 'barbell_bench_press_flat',
              name: 'Жим штанги лёжа',
              targetMuscle: 'chest',
              isBodyweight: false,
              restSeconds: 90,
              sets: [{ setNumber: 1, weightKg: 80, reps: 10, completed: true }],
            },
          ],
        });

        const session = {
          id: 's_awm_test',
          name: 'Тест',
          date: todayIso,
          startTime: '12:00',
          durationMinutes: 0,
          totalVolumeKg: 0,
          completedSets: 0,
          status: 'in_progress' as const,
          exercises: [
            {
              id: 'ex_awm_1',
              exerciseId: 'barbell_bench_press_flat',
              name: 'Жим штанги лёжа',
              targetMuscle: 'chest' as const,
              isBodyweight: false,
              requiredEquipment: 'barbell' as const,
              restSeconds: 90,
              sets: [{ setNumber: 1, weightKg: 80, reps: 10, completed: false }],
            },
          ],
        };

        flushSyncFn(() => {
          root.render(
            React.createElement(ActiveWorkoutModal, {
              session,
              onSave: () => ({ ok: true, error: null }),
              onCancel: () => {},
            })
          );
        });

        // Открываем модал редактирования веса и задаём 120 кг (чистый скачок +50%)
        const weightTileBtn = Array.from(container.querySelectorAll('button')).find((b) =>
          (b.title || '').includes('Нажмите для настройки веса')
        );
        if (!weightTileBtn) {
          throw new Error('Кнопка открытия редактирования веса не найдена в ActiveWorkoutModal');
        }
        flushSyncFn(() => {
          weightTileBtn.click();
        });

        const numInput = container.querySelector('input[type="number"]') as HTMLInputElement;
        const setNativeVal = Object.getOwnPropertyDescriptor(
          ctx.dom.window.HTMLInputElement.prototype,
          'value'
        )!.set!;
        setNativeVal.call(numInput, '120');
        flushSyncFn(() => {
          numInput.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
        });

        const saveWeightBtn = findButton(container, 'Сохранить');
        if (!saveWeightBtn) {
          throw new Error('Кнопка «Сохранить» веса не найдена');
        }
        flushSyncFn(() => {
          saveWeightBtn.click();
        });

        // Открылся диалог «Подтвердите скачок веса» (портал в document.body) -> в этот момент появляется жёсткий запрет (боль 1/10)!
        const confirmJumpBtn = findButton(ctx.dom.window.document.body, 'Подтвердить вес');
        if (!confirmJumpBtn) {
          throw new Error('Ожидался модал подтверждения аномального скачка 80 -> 120 кг');
        }
        StorageService.saveWellbeingCheckin({
          id: 'wb_active_veto',
          date: todayIso,
          jointPain: 1,
          createdAt: Date.now(),
        });

        flushSyncFn(() => {
          confirmJumpBtn.click();
        });

        // Вес 120 кг не должен примениться в черновике!
        const draftAfter = StorageService.getActiveDraft();
        const appliedWeight = draftAfter?.exercises[0]?.sets[0]?.weightKg;
        if (appliedWeight !== 80) {
          throw new Error(`Подтверждение при активном вето не смеет менять вес с 80 на ${appliedWeight}`);
        }
        if (!container.querySelector('[role="alert"]')) {
          throw new Error('После отклонения подтверждения при жёстком запрете должно показаться уведомление Safety Guard');
        }
      } catch (err) {
        scenarioErr = err;
      } finally {
        try {
          flushSyncFn(() => root.unmount());
        } catch {
          // ignore unmount failures
        }
        await new Promise((r) => setTimeout(r, 40));
        ctx.cleanup();
      }
      if (scenarioErr) throw scenarioErr;
    }

    // 4. CR-003 (UI <App />): Запуск ранее сохранённой программы с устаревшим targetWeight при новых ограничениях (боль 1/10) блокируется Safety Guard
    {
      const ctx = setupReactDomTestEnv();
      resetMigrationSessionFlagForTests();
      const container = ctx.dom.window.document.getElementById('root')!;
      const root = createRootFn(container);
      let scenarioErr: unknown = null;
      try {
        ctx.store.set('form_schema_version_v1', '11');
        const todayIso = formatLocalIsoDate(new Date());
        StorageService.updateProfile({ age: 29, weightKg: 80 });
        StorageService.saveWorkoutSession({
          id: 'w_app_prev',
          name: 'Жим',
          date: todayIso,
          startTime: '10:00',
          durationMinutes: 30,
          totalVolumeKg: 600,
          completedSets: 1,
          status: 'completed',
          exercises: [
            {
              id: 'e1',
              exerciseId: 'barbell_bench_press_flat',
              name: 'Жим штанги лёжа',
              targetMuscle: 'chest',
              isBodyweight: false,
              restSeconds: 90,
              sets: [{ setNumber: 1, weightKg: 60, reps: 10, completed: true }],
            },
          ],
        });
        StorageService.saveProgram({
          id: 'prog_saved_cr003',
          name: 'Сохранённый сплит',
          description: 'Старая программа',
          goal: 'Сила',
          daysPerWeek: 3,
          status: 'active',
          isCustom: true,
          createdAt: todayIso,
          workouts: [
            {
              id: 'day_saved_1',
              dayName: 'День груди',
              targetMuscleGroups: ['chest'],
              estimatedDuration: 45,
              exercises: [
                {
                  exerciseId: 'barbell_bench_press_flat',
                  name: 'Жим штанги лёжа',
                  targetMuscle: 'chest',
                  isBodyweight: false,
                  sets: 3,
                  reps: 8,
                  targetWeight: 62.5,
                  restSeconds: 90,
                },
              ],
            },
          ],
        });
        // Новое ограничение самочувствия после сохранения программы
        StorageService.saveWellbeingCheckin({
          id: 'wb_app_stale',
          date: todayIso,
          jointPain: 1,
          createdAt: Date.now(),
        });

        flushSyncFn(() => {
          root.render(React.createElement(AppComponent));
        });

        // Нажимаем «НАЧАТЬ ТРЕНИРОВКУ» на главном экране для запуска ранее сохранённой программы
        const startWorkoutBtn = findButton(container, 'НАЧАТЬ ТРЕНИРОВКУ');
        if (!startWorkoutBtn) {
          throw new Error('Кнопка «НАЧАТЬ ТРЕНИРОВКУ» сохранённой программы не найдена в App');
        }
        flushSyncFn(() => {
          startWorkoutBtn.click();
        });

        const bodyText = ctx.dom.window.document.body.textContent || '';
        if (
          !bodyText.includes('Запуск «День груди» заблокирован') ||
          !bodyText.includes('Safety Guard: блокировка')
        ) {
          throw new Error('Запуск ранее сохранённой программы при новых ограничениях должен блокироваться Safety Guard');
        }
        if (StorageService.getActiveDraft()) {
          throw new Error('При блокировке запуска сохранённой программы активная сессия не должна создаваться');
        }
      } catch (err) {
        scenarioErr = err;
      } finally {
        try {
          flushSyncFn(() => root.unmount());
        } catch {
          // ignore unmount failures
        }
        await new Promise((r) => setTimeout(r, 40));
        ctx.cleanup();
      }
      if (scenarioErr) throw scenarioErr;
    }

    // 5. Wellbeing Relevance (UI <App />): Подтверждение устаревшей (>2 дн.) боли по зонам без автозапуска при других ограничениях
    {
      const ctx = setupReactDomTestEnv();
      resetMigrationSessionFlagForTests();
      const container = ctx.dom.window.document.getElementById('root')!;
      const root = createRootFn(container);
      let scenarioErr: unknown = null;
      try {
        ctx.store.set('form_schema_version_v1', '11');
        const now = new Date();
        const todayIso = formatLocalIsoDate(now);
        const fiveDaysAgo = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 5, 12, 0, 0);
        const staleIso = formatLocalIsoDate(fiveDaysAgo);

        StorageService.updateProfile({ age: 30, weightKg: 80 });
        StorageService.saveProgram({
          id: 'prog_stale_pain_ui',
          name: 'Сплит проверки боли',
          description: 'Тест устаревшей боли',
          goal: 'Сила',
          daysPerWeek: 3,
          status: 'active',
          isCustom: true,
          createdAt: staleIso,
          workouts: [
            {
              id: 'day_stale_1',
              dayName: 'Силовая тренировка',
              targetMuscleGroups: ['chest', 'quads'],
              estimatedDuration: 45,
              exercises: [
                {
                  exerciseId: 'barbell_bench_press_flat',
                  name: 'Жим штанги лёжа',
                  targetMuscle: 'chest',
                  isBodyweight: false,
                  sets: 3,
                  reps: 8,
                  targetWeight: 0,
                  restSeconds: 90,
                },
                {
                  exerciseId: 'barbell_back_squats',
                  name: 'Приседания со штангой',
                  targetMuscle: 'quads',
                  isBodyweight: false,
                  sets: 3,
                  reps: 8,
                  targetWeight: 0,
                  restSeconds: 90,
                },
              ],
            },
          ],
        });

        // Устаревшая (5 дн.) боль сразу по двум зонам: chest: 3 и quads: 3
        StorageService.saveWellbeingCheckin({
          id: 'wb_stale_ui_1',
          date: staleIso,
          painByMuscle: { chest: 3, quads: 3 },
          createdAt: fiveDaysAgo.getTime(),
        });

        flushSyncFn(() => {
          root.render(React.createElement(AppComponent));
        });

        const startBtn = findButton(container, 'НАЧАТЬ ТРЕНИРОВКУ');
        if (!startBtn) {
          throw new Error('Кнопка «НАЧАТЬ ТРЕНИРОВКУ» не найдена для сценария устаревшей боли');
        }
        flushSyncFn(() => {
          startBtn.click();
        });

        const body = ctx.dom.window.document.body;
        if (!(body.textContent || '').includes('Устаревшая отметка о боли')) {
          throw new Error('В модале блокировки должен отображаться запрос подтверждения устаревшей боли');
        }

        // 1) Нажимаем «Боль сохраняется» по первой зоне (chest) -> дата обновляется на сегодня, но блокировка НЕ ослабляется
        const keepPainBtns = Array.from(body.querySelectorAll('button')).filter((b) =>
          (b.textContent || '').includes('Боль сохраняется')
        );
        if (keepPainBtns.length !== 2) {
          throw new Error(`Ожидались 2 кнопки «Боль сохраняется», найдено ${keepPainBtns.length}`);
        }
        flushSyncFn(() => {
          keepPainBtns[0].click();
        });

        const { getCurrentSafetyContext } = await import('../../services/safetyContext');
        const ctxAfterKeep = getCurrentSafetyContext(now);
        if (
          ctxAfterKeep.painByMuscle?.chest !== 3 ||
          ctxAfterKeep.painByMuscle?.quads !== 3 ||
          (ctxAfterKeep.stalePainAreas || []).length !== 1 ||
          ctxAfterKeep.stalePainAreas![0].zoneKey !== 'quads'
        ) {
          throw new Error('Подтверждение «Боль сохраняется» по chest должно освежить chest и оставить quads stale');
        }
        if (container.querySelector('[aria-label="Масштаб"]') || StorageService.getActiveDraft()) {
          throw new Error('После «Боль сохраняется» тренировка не смеет запускаться');
        }

        // 2) Нажимаем «Боль прошла (0)» по оставшейся устаревшей зоне (quads) -> chest: 3 всё ещё свежая, автозапуска быть НЕ ДОЛЖНО!
        const clearBtnsAfterKeep = Array.from(body.querySelectorAll('button')).filter((b) =>
          (b.textContent || '').includes('Боль прошла (0)')
        );
        if (clearBtnsAfterKeep.length !== 1) {
          throw new Error(`Ожидалась 1 кнопка «Боль прошла (0)» для quads, найдено ${clearBtnsAfterKeep.length}`);
        }
        flushSyncFn(() => {
          clearBtnsAfterKeep[0].click();
        });

        const ctxAfterPartialClear = getCurrentSafetyContext(now);
        if (
          ctxAfterPartialClear.painByMuscle?.quads !== undefined ||
          ctxAfterPartialClear.painByMuscle?.chest !== 3 ||
          ctxAfterPartialClear.wellbeingFreshnessStatus !== 'fresh'
        ) {
          throw new Error('Снятие quads: 0 должно сохранить свежую боль chest: 3');
        }
        if (!(body.textContent || '').includes('Safety Guard: блокировка') || StorageService.getActiveDraft()) {
          throw new Error('При сохранённой боли в груди частичное снятие quads не смеет запускать тренировку автоматически');
        }

        // 3) Сценарий чистого снятия последнего ограничения: закрываем модал, оставляем единственную устаревшую зону chest: 3 и подтверждаем «Боль прошла (0)»
        StorageService.saveWellbeingCheckin({
          id: 'wb_stale_ui_1',
          date: staleIso,
          painByMuscle: { chest: 3 },
          createdAt: fiveDaysAgo.getTime(),
        });
        // Оставляем только этот старый чекин с тем же chest: 3, удалив сегодняшний
        const todayRecords = StorageService.getWellbeingCheckins().filter((c) => c.date === todayIso);
        for (const r of todayRecords) {
          StorageService.deleteWellbeingCheckin(r.id);
        }

        const closeModalBtn = findButton(body, 'Закрыть');
        if (closeModalBtn) {
          flushSyncFn(() => {
            closeModalBtn.click();
          });
        }
        await new Promise((r) => setTimeout(r, 260));
        const restartBtn = findButton(container, 'НАЧАТЬ ТРЕНИРОВКУ');
        if (!restartBtn) {
          throw new Error('Кнопка «НАЧАТЬ ТРЕНИРОВКУ» не найдена для повторного открытия');
        }
        flushSyncFn(() => {
          restartBtn.click();
        });
        const finalClearBtn = findButton(body, 'Боль прошла (0)');
        if (!finalClearBtn) {
          throw new Error('Кнопка «Боль прошла (0)» не найдена при единственной устаревшей зоне');
        }
        flushSyncFn(() => {
          finalClearBtn.click();
        });
        await new Promise((r) => setTimeout(r, 260));

        // После снятия единственного ограничения повторная проверка Safety Guard прошла и тренировка открылась
        if ((body.textContent || '').includes('Safety Guard: блокировка')) {
          throw new Error('После снятия всех ограничений модал блокировки должен закрыться');
        }
        if (!(body.textContent || '').includes('Силовая тренировка') || !body.querySelector('[aria-label="Масштаб"]')) {
          throw new Error('После снятия последнего ограничения тренировка должна открыться');
        }
      } catch (err) {
        scenarioErr = err;
      } finally {
        try {
          flushSyncFn(() => root.unmount());
        } catch {
          // ignore unmount failures
        }
        await new Promise((r) => setTimeout(r, 40));
        ctx.cleanup();
      }
      if (scenarioErr) throw scenarioErr;
    }

    return {
      group,
      name,
      passed: true,
      details:
        'UI проверен: раскрытая карточка каталога, блокировка targetWeight в ProgramEditorModal, отказ запуска устаревшей программы в App, подтверждение устаревшей боли без автозапуска и отказ подтверждения при жёстком вето в ActiveWorkoutModal',
    };
  } catch (err: any) {
    return {
      group,
      name,
      passed: false,
      details: err?.message || String(err),
    };
  } finally {
    if (prevSkipAnimations !== undefined) {
      const { MotionGlobalConfig } = await import('framer-motion');
      MotionGlobalConfig.skipAnimations = prevSkipAnimations;
    }
    console.error = originalConsoleError;
  }
}

export async function runProgramGeneratorIntegrationTests(): Promise<TestCaseResult[]> {
  const { generateWorkoutProgram, generateLocalTemplateProgram } = await import(
    '../../services/programGenerator'
  );
  const { getUnifiedCatalog } = await import('../catalog');
  const { HEALTH_RESTRICTION_PRESETS } = await import('../safetyGuard');
  const { checkWorkoutLaunchSafety } = await import('../../services/safetyContext');

  const withMockEnv = async (
    fetchImpl: (input: any, init?: any) => Promise<any>,
    fn: () => Promise<void>
  ) => {
    const prevStorageDesc = Object.getOwnPropertyDescriptor(globalThis, 'localStorage');
    const prevFetchDesc = Object.getOwnPropertyDescriptor(globalThis, 'fetch');
    const store = new Map<string, string>();
    const mockStorage: Storage = {
      get length() {
        return store.size;
      },
      clear() {
        store.clear();
      },
      getItem(k: string) {
        return store.has(k) ? store.get(k)! : null;
      },
      key(idx: number) {
        return Array.from(store.keys())[idx] ?? null;
      },
      removeItem(k: string) {
        store.delete(k);
      },
      setItem(k: string, v: string) {
        store.set(k, String(v));
      },
    };
    Object.defineProperty(globalThis, 'localStorage', {
      configurable: true,
      writable: true,
      value: mockStorage,
    });
    Object.defineProperty(globalThis, 'fetch', {
      configurable: true,
      writable: true,
      value: fetchImpl,
    });
    resetMigrationSessionFlagForTests();

    try {
      await fn();
    } finally {
      resetMigrationSessionFlagForTests();
      if (prevStorageDesc) {
        Object.defineProperty(globalThis, 'localStorage', prevStorageDesc);
      } else {
        delete (globalThis as any).localStorage;
      }
      if (prevFetchDesc) {
        Object.defineProperty(globalThis, 'fetch', prevFetchDesc);
      } else {
        delete (globalThis as any).fetch;
      }
    }
  };

  const setSelectedEquipment = (ids: string[]) => {
    const current = StorageService.getEquipmentList();
    StorageService.saveEquipmentList(
      current.map((item) => ({
        ...item,
        selected: ids.includes(item.id),
      }))
    );
  };

  const runCase = async (name: string, fn: () => Promise<string>): Promise<TestCaseResult> => {
    try {
      const details = await fn();
      return { group: 'Program Generator (AI/Integration)', name, passed: true, details };
    } catch (err: any) {
      return {
        group: 'Program Generator (AI/Integration)',
        name,
        passed: false,
        details: err?.message || String(err),
      };
    }
  };

  const results: TestCaseResult[] = [];

  // 1. AI-путь: добавление валидных упражнений из каталога с нормализацией
  results.push(
    await runCase(
      'AI-путь принимает валидные упражнения из каталога и нормализует их поля',
      async () => {
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Сила',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['chest', 'back'],
                    exercises: [
                      {
                        name: 'Жим штанги лежа',
                        targetMuscle: 'chest',
                        sets: 4,
                        reps: 8,
                        isBodyweight: true, // заведомо неверный флаг от AI — должен перезаписаться из каталога
                        restSeconds: 90,
                      },
                      {
                        name: 'Тяга штанги в наклоне',
                        targetMuscle: 'back',
                        sets: 4,
                        reps: 10,
                        restSeconds: 90,
                      },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            setSelectedEquipment(['barbell']);
            const res = await generateWorkoutProgram({
              goal: 'Сила',
              daysPerWeek: 2,
              duration: 60,
              experience: 'Средний',
              preferredDays: ['Пн', 'Чт'],
            });
            if (res.source !== 'ai') throw new Error(`Ожидался source=ai, получен ${res.source}`);
            const day1 = res.program.workouts[0];
            if (!day1 || day1.exercises.length !== 2) {
              throw new Error(`Ожидалось 2 упражнения, получено ${day1?.exercises.length}`);
            }
            if (day1.exercises[0].exerciseId !== 'barbell_bench_press_flat') {
              throw new Error(`Неверный exerciseId: ${day1.exercises[0].exerciseId}`);
            }
            if (day1.exercises[0].isBodyweight !== false) {
              throw new Error('isBodyweight должен браться из каталога, а не из сырого ответа AI');
            }
            if (!(day1.exercises[0].targetWeight > 0) || day1.exercises[0].targetWeightOrigin !== 'auto') {
              throw new Error(`targetWeight в шаблоне должен быть обоснованно подобран (> 0, origin=auto), получено ${day1.exercises[0].targetWeight} (${day1.exercises[0].targetWeightOrigin})`);
            }
            if (day1.targetMuscleGroups[1] !== 'lats') {
              throw new Error(`Ожидалась нормализация 'back' -> 'lats', получено ${day1.targetMuscleGroups[1]}`);
            }
          }
        );
        return 'Валидные упражнения AI подтверждены по каталогу';
      }
    )
  );

  // 2. AI-путь: отклонение вымышленных упражнений и частичных совпадений вне каталога
  results.push(
    await runCase(
      'AI-путь отклоняет вымышленные упражнения и частичные совпадения вне каталога',
      async () => {
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Mixed',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['quads', 'chest'],
                    exercises: [
                      { name: 'Приседания с гантелями', targetMuscle: 'quads', sets: 3, reps: 12 },
                      { name: 'Космический жим гантелей Х99', targetMuscle: 'chest', sets: 4, reps: 10 },
                      { name: 'Приседания', targetMuscle: 'quads', sets: 3, reps: 10 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 28, weightKg: 75 });
            setSelectedEquipment(['dumbbells_adjustable']);
            const res = await generateWorkoutProgram({
              goal: 'Развитие мышц',
              daysPerWeek: 2,
              duration: 60,
              experience: 'Средний',
              preferredDays: ['Пн', 'Чт'],
            });
            const exList = res.program.workouts.flatMap((w) => w.exercises);
            if (exList.length !== 1 || exList[0].name !== 'Приседания с гантелями') {
              throw new Error(
                `Должно остаться только 1 подтверждённое упражнение, получено: ${exList.map((e) => e.name).join(', ')}`
              );
            }
            if (exList.some((e) => (e.exerciseId || '').startsWith('ex_gen_'))) {
              throw new Error('Запрещено генерировать фиктивные ID ex_gen_*');
            }
          }
        );
        return 'Вымышленные и частичные названия AI отфильтрованы';
      }
    )
  );

  // 3. AI-путь: отклонение упражнений с отсутствующим оборудованием и допустимая замена
  results.push(
    await runCase(
      'AI-путь отклоняет упражнения без доступного оборудования и заменяет только допустимыми из каталога',
      async () => {
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Equipment Test',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['chest', 'quads'],
                    exercises: [
                      { name: 'Жим штанги лёжа', targetMuscle: 'chest', sets: 4, reps: 8 },
                      { name: 'Приседания со штангой', targetMuscle: 'quads', sets: 4, reps: 8 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            setSelectedEquipment(['dumbbells_adjustable']);
            const res = await generateWorkoutProgram({
              goal: 'Сила',
              daysPerWeek: 2,
              duration: 60,
              experience: 'Средний',
              preferredDays: ['Пн', 'Чт'],
            });
            const exList = res.program.workouts.flatMap((w) => w.exercises);
            if (exList.length === 0) {
              throw new Error('Для dumbbells_adjustable должны подбираться допустимые замены из каталога');
            }
            for (const ex of exList) {
              if (ex.name === 'Жим штанги лёжа' || ex.name === 'Приседания со штангой') {
                throw new Error(`Упражнение со штангой ${ex.name} не должно было пройти при наличии только гантелей`);
              }
              if (ex.requiredEquipment !== 'dumbbells_adjustable') {
                throw new Error(`Замена ${ex.name} требует ${ex.requiredEquipment}, а не dumbbells_adjustable`);
              }
            }
          }
        );
        return 'Упражнения с отсутствующим оборудованием отклонены и безопасно заменены';
      }
    )
  );

  // 4. AI-путь: блокировка по Safety Guard и отказ при отсутствии альтернатив / оборудования
  results.push(
    await runCase(
      'AI-путь уважает Safety Guard и корректно сообщает об ошибке при отсутствии альтернатив или оборудования',
      async () => {
        // А) Safety Guard блокирует приседания и боль/исключения -> AI не добавляет запрещённые упражнения
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Safety',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['quads', 'chest'],
                    exercises: [
                      { name: 'Приседания со штангой', targetMuscle: 'quads', sets: 3, reps: 8 },
                      { name: 'Жим штанги лёжа', targetMuscle: 'chest', sets: 3, reps: 8 },
                      { name: 'Румынская тяга со штангой', targetMuscle: 'hamstrings', sets: 3, reps: 10 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            setSelectedEquipment(['barbell']);
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              excludedExercises: ['Жим штанги лёжа'],
              healthRestrictions: [HEALTH_RESTRICTION_PRESETS.PROTECT_KNEES],
            });
            const res = await generateWorkoutProgram({
              goal: 'Сила',
              daysPerWeek: 2,
              duration: 60,
              experience: 'Средний',
              preferredDays: ['Пн', 'Чт'],
            });
            const names = res.program.workouts.flatMap((w) => w.exercises.map((e) => e.name));
            if (names.includes('Приседания со штангой')) {
              throw new Error('PROTECT_KNEES должен блокировать Приседания со штангой в AI-программе');
            }
            if (names.includes('Жим штанги лёжа')) {
              throw new Error('excludedExercises должен блокировать Жим штанги лёжа в AI-программе');
            }
            const safety = checkWorkoutLaunchSafety(res.program.workouts.flatMap((w) => w.exercises));
            if (!safety.allowed) {
              throw new Error(`Итоговая AI-программа не прошла Safety Guard: ${safety.vetoReasons.join('; ')}`);
            }
          }
        );

        // Б) AI вернул только недопустимые упражнения без альтернатив (jump_rope + AVOID_SHARP_JUMPS) -> явная ошибка
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Empty Fail',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['calves'],
                    exercises: [{ name: 'Прыжки на скакалке', targetMuscle: 'calves', sets: 3, reps: 50 }],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            setSelectedEquipment(['jump_rope']);
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              healthRestrictions: [HEALTH_RESTRICTION_PRESETS.AVOID_SHARP_JUMPS],
            });
            let failedCleanly = false;
            try {
              await generateWorkoutProgram({
                goal: 'Выносливость',
                daysPerWeek: 2,
                duration: 45,
                experience: 'Средний',
                preferredDays: ['Пн', 'Чт'],
              });
            } catch (err: any) {
              failedCleanly = String(err?.message || '').includes('Не удалось составить программу');
            }
            if (!failedCleanly) {
              throw new Error('AI-путь при отсутствии безопасных альтернатив должен выбросить понятную ошибку, а не вернуть пустую программу');
            }
          }
        );

        // В) Пустой инвентарь при фолбэке на локальный генератор -> явная ошибка, без подстановки bodyweight
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({ success: false, fallback: true }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            setSelectedEquipment([]);
            let failedNoEquip = false;
            try {
              await generateWorkoutProgram({
                goal: 'Сила',
                daysPerWeek: 3,
                duration: 60,
                experience: 'Средний',
                preferredDays: ['Пн', 'Ср', 'Пт'],
              });
            } catch (err: any) {
              failedNoEquip = String(err?.message || '').includes('инвентарь');
            }
            if (!failedNoEquip) {
              throw new Error('generateWorkoutProgram с пустым инвентарём обязан возвращать ошибку выбора оборудования');
            }
          }
        );

        return 'Safety Guard и отказ при отсутствии альтернатив/инвентаря в AI-пути подтверждены';
      }
    )
  );

  // 5. Согласованность (паритет) правил AI-пути и локального пути
  results.push(
    await runCase(
      'Единый конвейер обеспечивает паритет каталога, оборудования и Safety Guard между AI и локальным путём',
      async () => {
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Parity',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['lats', 'quads', 'chest'],
                    exercises: [
                      { name: 'Тяга гантели одной рукой', targetMuscle: 'lats', sets: 3, reps: 10 },
                      { name: 'Подтягивания широким хватом', targetMuscle: 'lats', sets: 3, reps: 8 },
                      { name: 'Жим штанги лёжа', targetMuscle: 'chest', sets: 3, reps: 8 },
                      { name: 'Приседания с гантелями', targetMuscle: 'quads', sets: 3, reps: 10 },
                      { name: 'Выдуманное упражнение', targetMuscle: 'chest', sets: 3, reps: 10 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 32, weightKg: 82 });
            const allowedEq = ['dumbbells_adjustable', 'pullup_bar'];
            setSelectedEquipment(allowedEq);
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              excludedExercises: ['Подтягивания широким хватом'],
              healthRestrictions: [HEALTH_RESTRICTION_PRESETS.PROTECT_KNEES],
            });

            const params = {
              goal: 'Развитие мышц',
              daysPerWeek: 3,
              duration: 60,
              experience: 'Средний',
              preferredDays: ['Пн', 'Ср', 'Пт'],
            };

            const aiResult = await generateWorkoutProgram(params);
            const localResult = generateLocalTemplateProgram(params);

            const catalogIds = new Set(getUnifiedCatalog([]).map((e) => e.id));
            for (const [label, prog] of [
              ['AI', aiResult.program],
              ['Local', localResult],
            ] as const) {
              const allEx = prog.workouts.flatMap((w) => w.exercises);
              if (allEx.length === 0) {
                throw new Error(`${label}: программа не должна быть пустой`);
              }
              for (const ex of allEx) {
                if (!ex.exerciseId || !catalogIds.has(ex.exerciseId)) {
                  throw new Error(`${label}: ${ex.name} не из каталога`);
                }
                if (!allowedEq.includes(ex.requiredEquipment || '')) {
                  throw new Error(`${label}: ${ex.name} использует недоступное оборудование ${ex.requiredEquipment}`);
                }
                if (ex.name === 'Подтягивания широким хватом' || ex.name === 'Приседания с гантелями') {
                  throw new Error(`${label}: запрещённое упражнение ${ex.name} прошло фильтр`);
                }
              }
              const safety = checkWorkoutLaunchSafety(allEx);
              if (!safety.allowed) {
                throw new Error(`${label}: не пройдена итоговая проверка Safety Guard: ${safety.vetoReasons.join('; ')}`);
              }
            }

            // Валидное упражнение 'Тяга гантели одной рукой' не должно быть ложно заблокировано ни в одном из путей
            const aiNames = aiResult.program.workouts.flatMap((w) => w.exercises.map((e) => e.name));
            if (!aiNames.includes('Тяга гантели одной рукой')) {
              throw new Error('AI-путь ложно заблокировал валидное упражнение Тяга гантели одной рукой');
            }
          }
        );
        return 'Оба пути соблюдают идентичные правила без ложных блокировок';
      }
    )
  );

  // 6. Режим зала vs дома в generateWorkoutProgram (обновление одиночных домашних упражнений от AI и разрешение доп. упражнений)
  results.push(
    await runCase(
      'Условия тренировок: в полном зале простые отжимания/приседания без веса не подменяют силовые, но допустимы как доп. упражнения',
      async () => {
        // А) Зал (full_gym + location: 'В зале'): одиночные домашние упражнения от AI заменяются на зальные,
        // а дополнительное домашнее упражнение при уже имеющемся жиме штанги сохраняется
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Gym Test',
                workouts: [
                  {
                    dayName: 'День 1: Грудь и Ноги',
                    targetMuscleGroups: ['chest', 'quads'],
                    exercises: [
                      { name: 'Отжимания классические', targetMuscle: 'chest', sets: 3, reps: 15 },
                      { name: 'Приседания с собственным весом', targetMuscle: 'quads', sets: 3, reps: 15 },
                    ],
                  },
                  {
                    dayName: 'День 2: Грудь (База + Дополнение)',
                    targetMuscleGroups: ['chest'],
                    exercises: [
                      { name: 'Жим штанги лёжа', targetMuscle: 'chest', sets: 4, reps: 8 },
                      { name: 'Отжимания классические', targetMuscle: 'chest', sets: 3, reps: 15 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            StorageService.applyEquipmentPreset('full_gym');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: 'В зале',
              level: 'Средний',
            });

            const res = await generateWorkoutProgram({
              goal: 'Развитие мышц',
              daysPerWeek: 2,
              duration: 60,
              experience: 'Средний (1-3 года)',
              preferredDays: ['Пн', 'Чт'],
            });

            const day1 = res.program.workouts[0].exercises;
            if (day1.some((e) => e.requiredEquipment === 'bodyweight')) {
              throw new Error(
                `В полноценном зале одиночные домашние упражнения должны были замениться на зальные: ${day1.map((e) => `${e.name}(${e.requiredEquipment})`).join(', ')}`
              );
            }

            const day2Names = res.program.workouts[1].exercises.map((e) => e.name);
            if (!day2Names.includes('Жим штанги лёжа') || !day2Names.includes('Отжимания классические')) {
              throw new Error(
                `Дополнительные домашние упражнения при наличии основного зального должны допускаться: ${day2Names.join(', ')}`
              );
            }
          }
        );

        // Б) Домашний режим (fallback на алгоритмический генератор с home_minimal + location: 'Дома')
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({ success: false, fallback: true }),
          }),
          async () => {
            StorageService.updateProfile({ age: 26, weightKg: 70 });
            StorageService.applyEquipmentPreset('home_minimal');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: 'Дома',
              level: 'Начинающий',
            });

            const homeRes = await generateWorkoutProgram({
              goal: 'Общая физическая подготовка',
              daysPerWeek: 3,
              duration: 45,
              experience: 'Новичок (до 6 месяцев)',
              preferredDays: ['Пн', 'Ср', 'Пт'],
            });

            const allowedHome = new Set(['bodyweight', 'pullup_bar', 'resistance_bands', 'jump_rope']);
            const homeAll = homeRes.program.workouts.flatMap((w) => w.exercises);
            if (homeAll.length === 0) {
              throw new Error('Домашний режим должен сгенерировать упражнения');
            }
            for (const ex of homeAll) {
              if (!allowedHome.has(ex.requiredEquipment || '')) {
                throw new Error(`Домашний режим использовал недоступное оборудование: ${ex.name} (${ex.requiredEquipment})`);
              }
            }
          }
        );

        return 'Интеграция зального приоритета, допустимых дополнений и домашнего режима подтверждена';
      }
    )
  );

  // 7. API generateWorkoutProgram: пустые, пробельные и некорректные значения location и experience
  results.push(
    await runCase(
      'API generateWorkoutProgram: пустые, пробельные и некорректные location и experience безопасно определяют среду и уровень по умолчанию',
      async () => {
        // А) Fallback на локальный генератор с full_gym и пробелами в location / experience
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({ success: false, fallback: true }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            StorageService.applyEquipmentPreset('full_gym');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: '   ' as any,
              level: '   ' as any,
            });

            const res = await generateWorkoutProgram({
              goal: 'Развитие мышц',
              daysPerWeek: 3,
              duration: 60,
              experience: '   ',
              location: '   ',
              preferredDays: ['Пн', 'Ср', 'Пт'],
            });

            if (!res.program.name.includes('Средний')) {
              throw new Error(`При пустом/пробельном experience ожидался дефолт 'Средний': ${res.program.name}`);
            }
            const chestEx = res.program.workouts[0].exercises.find((e) =>
              e.targetMuscle.startsWith('chest')
            );
            if (!chestEx || chestEx.requiredEquipment !== 'barbell') {
              throw new Error(
                `При full_gym и пробельной location среда должна определяться как зал (barbell), получено: ${chestEx?.name} (${chestEx?.requiredEquipment})`
              );
            }
          }
        );

        // Б) AI-путь с некорректными типами/значениями location и experience при full_gym
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Invalid Params Gym Test',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['chest'],
                    exercises: [
                      { name: 'Отжимания классические', targetMuscle: 'chest', sets: 3, reps: 15 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 29, weightKg: 78 });
            StorageService.applyEquipmentPreset('full_gym');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: '' as any,
              level: '' as any,
            });

            const res = await generateWorkoutProgram({
              goal: 'Развитие мышц',
              daysPerWeek: 2,
              duration: 60,
              experience: 42 as any,
              location: 'Марс_999' as any,
              preferredDays: ['Пн', 'Чт'],
            });

            const ex = res.program.workouts[0].exercises[0];
            if (!ex || ex.requiredEquipment === 'bodyweight') {
              throw new Error(
                `При full_gym и некорректных location/experience AI-путь должен определить среду зала и заменить одиночные отжимания на силовой вариант, получено: ${ex?.name}`
              );
            }
          }
        );

        // В) Fallback с home_minimal и невалидными location/experience -> строгий домашний режим
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({ success: false, fallback: true }),
          }),
          async () => {
            StorageService.updateProfile({ age: 25, weightKg: 70 });
            StorageService.applyEquipmentPreset('home_minimal');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: '' as any,
              level: '' as any,
            });

            const homeRes = await generateWorkoutProgram({
              goal: 'Общая физическая подготовка',
              daysPerWeek: 3,
              duration: 60,
              experience: 'unknown_level_xyz',
              location: null as any,
              preferredDays: ['Пн', 'Ср', 'Пт'],
            });

            const allowedHome = new Set(['bodyweight', 'pullup_bar', 'resistance_bands', 'jump_rope']);
            const allEx = homeRes.program.workouts.flatMap((w) => w.exercises);
            if (allEx.length === 0 || allEx.some((e) => !allowedHome.has(e.requiredEquipment || ''))) {
              throw new Error(
                `При home_minimal и невалидной location должен выбираться только домашний инвентарь`
              );
            }
          }
        );

        return 'API корректно обрабатывает пустые, пробельные и некорректные значения location и experience';
      }
    )
  );

  // 8. API generateWorkoutProgram: исключение всех зальных упражнений для группы мышц через excludedExercises
  results.push(
    await runCase(
      'API generateWorkoutProgram: при исключении всех зальных упражнений группы мышц выбирается безопасный резерв без обхода Safety Guard',
      async () => {
        const catalog = getUnifiedCatalog(StorageService.getCustomExercises());
        const excludedNonBodyweightChest = Array.from(
          new Set(
            catalog
              .filter(
                (entry) =>
                  entry.primaryMuscle.startsWith('chest') &&
                  entry.requiredEquipment !== 'bodyweight'
              )
              .map((entry) => entry.name)
          )
        );
        const excludedNormSet = new Set(
          excludedNonBodyweightChest.map((n) => n.trim().toLowerCase().replace(/ё/g, 'е'))
        );

        // А) AI-путь: AI предлагает исключённый жим штанги, а все зальные жимы/сведения груди заблокированы
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI Excluded Chest Gym Test',
                workouts: [
                  {
                    dayName: 'День 1: Грудь и Ноги',
                    targetMuscleGroups: ['chest', 'quads'],
                    exercises: [
                      { name: 'Жим штанги лёжа', targetMuscle: 'chest', sets: 4, reps: 8 },
                      { name: 'Приседания со штангой', targetMuscle: 'quads', sets: 4, reps: 8 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 82 });
            StorageService.applyEquipmentPreset('full_gym');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: 'В зале',
              level: 'Средний',
              excludedExercises: excludedNonBodyweightChest,
            });

            const res = await generateWorkoutProgram({
              goal: 'Развитие мышц',
              daysPerWeek: 2,
              duration: 60,
              experience: 'Средний (1-3 года)',
              preferredDays: ['Пн', 'Чт'],
              location: 'В зале',
              excludedExercises: excludedNonBodyweightChest,
            });

            const day1 = res.program.workouts[0].exercises;
            for (const ex of day1) {
              if (excludedNormSet.has(ex.name.trim().toLowerCase().replace(/ё/g, 'е'))) {
                throw new Error(`Исключённое упражнение попало в AI-программу: ${ex.name}`);
              }
            }
            const chestRes = day1.find((e) => e.targetMuscle.startsWith('chest'));
            const quadsRes = day1.find((e) => e.targetMuscle.startsWith('quads'));
            if (!chestRes || chestRes.requiredEquipment !== 'bodyweight') {
              throw new Error(
                `При исключении всех зальных упражнений груди AI-путь должен выбрать безопасный bodyweight-резерв, получено: ${chestRes?.name} (${chestRes?.requiredEquipment})`
              );
            }
            if (!quadsRes || quadsRes.name !== 'Приседания со штангой') {
              throw new Error(
                `Неисключённые группы (ноги) должны сохранять зальные упражнения, получено: ${quadsRes?.name}`
              );
            }
            const launchSafety = checkWorkoutLaunchSafety(
              day1.map((e) => ({ name: e.name, targetMuscle: e.targetMuscle }))
            );
            if (!launchSafety.allowed) {
              throw new Error(`Safety Guard заблокировал AI-резерв: ${launchSafety.vetoReasons.join('; ')}`);
            }
          }
        );

        // Б) Fallback на алгоритмический путь при исключении всех зальных упражнений на грудь
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({ success: false, fallback: true }),
          }),
          async () => {
            StorageService.updateProfile({ age: 30, weightKg: 82 });
            StorageService.applyEquipmentPreset('full_gym');
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: 'В зале',
              level: 'Средний',
              excludedExercises: excludedNonBodyweightChest,
            });

            const res = await generateWorkoutProgram({
              goal: 'Развитие мышц',
              daysPerWeek: 3,
              duration: 60,
              experience: 'Средний (1-3 года)',
              preferredDays: ['Пн', 'Ср', 'Пт'],
              location: 'В зале',
              excludedExercises: excludedNonBodyweightChest,
            });

            const allEx = res.program.workouts.flatMap((w) => w.exercises);
            for (const ex of allEx) {
              if (excludedNormSet.has(ex.name.trim().toLowerCase().replace(/ё/g, 'е'))) {
                throw new Error(`Исключённое упражнение попало в локальную программу: ${ex.name}`);
              }
            }
            const chestRes = res.program.workouts[0].exercises.find((e) =>
              e.targetMuscle.startsWith('chest')
            );
            if (!chestRes || chestRes.requiredEquipment !== 'bodyweight') {
              throw new Error(
                `В локальном API при исключении всех зальных жимов ожидался bodyweight-резерв, получено: ${chestRes?.name}`
              );
            }
            const launchSafety = checkWorkoutLaunchSafety(
              allEx.map((e) => ({ name: e.name, targetMuscle: e.targetMuscle }))
            );
            if (!launchSafety.allowed) {
              throw new Error(`Safety Guard не прошёл для локального резерва: ${launchSafety.vetoReasons.join('; ')}`);
            }
          }
        );

        // В) Полное исключение всех упражнений каталога: AI-путь обязан вернуть ошибку, а не маскировать обход
        await withMockEnv(
          async () => ({
            ok: true,
            json: async () => ({
              success: true,
              program: {
                name: 'AI All Excluded Test',
                workouts: [
                  {
                    dayName: 'День 1',
                    targetMuscleGroups: ['chest'],
                    exercises: [
                      { name: 'Жим штанги лёжа', targetMuscle: 'chest', sets: 4, reps: 8 },
                    ],
                  },
                ],
              },
            }),
          }),
          async () => {
            StorageService.applyEquipmentPreset('full_gym');
            const allCatalogNames = Array.from(new Set(catalog.map((e) => e.name)));
            StorageService.saveUserParameters({
              ...StorageService.getUserParameters(),
              location: 'В зале',
              excludedExercises: allCatalogNames,
            });

            let threw = false;
            try {
              await generateWorkoutProgram({
                goal: 'Сила',
                daysPerWeek: 2,
                duration: 60,
                experience: 'Средний',
                preferredDays: ['Пн', 'Чт'],
                location: 'В зале',
                excludedExercises: allCatalogNames,
              });
            } catch (err: any) {
              threw = String(err?.message || '').includes('Не удалось составить программу');
            }
            if (!threw) {
              throw new Error('При полном исключении всех упражнений API не должен обходить Safety Guard или маскировать ошибку');
            }
          }
        );

        return 'Исключение всех зальных упражнений для группы мышц и полный запрет корректно обработаны без обхода Safety Guard';
      }
    )
  );

  return results;
}

export async function runActiveWorkoutAutosaveTests(): Promise<TestCaseResult[]> {
  const group = 'ActiveWorkoutModal Autosave';
  const results: TestCaseResult[] = [];

  const originalConsoleError = console.error;
  let prevSkipAnimations: boolean | undefined;

  try {
    console.error = () => {};
    const envInit = setupReactDomTestEnv();
    let ActiveWorkoutModal: any;
    let AUTOSAVE_DEBOUNCE_MS = 300;
    let createRootFn: any;
    let flushSyncFn: any;

    try {
      const [{ createRoot, flushSync }, fm, mod] = await Promise.all([
        getReactDomHelpers(),
        import('framer-motion'),
        import('../../components/ActiveWorkoutModal'),
      ]);
      createRootFn = createRoot;
      flushSyncFn = flushSync;
      prevSkipAnimations = fm.MotionGlobalConfig.skipAnimations;
      fm.MotionGlobalConfig.skipAnimations = true;
      ActiveWorkoutModal = mod.ActiveWorkoutModal;
      AUTOSAVE_DEBOUNCE_MS = mod.AUTOSAVE_DEBOUNCE_MS ?? 300;
    } finally {
      await new Promise((r) => setTimeout(r, 20));
      envInit.cleanup();
    }

    const { formatLocalIsoDate } = await import('../dateUtils');

    const createTestSession = () => ({
      id: `sess_autosave_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      name: 'Жимовой день',
      date: formatLocalIsoDate(new Date()),
      startTime: '12:00',
      durationMinutes: 0,
      totalVolumeKg: 0,
      completedSets: 0,
      status: 'in_progress' as const,
      exercises: [
        {
          id: 'ex_as_1',
          exerciseId: 'barbell_bench_press_flat',
          name: 'Жим штанги лёжа',
          targetMuscle: 'chest' as const,
          isBodyweight: false,
          requiredEquipment: 'barbell' as const,
          restSeconds: 90,
          sets: [
            { setNumber: 1, weightKg: 80, reps: 10, completed: false },
            { setNumber: 2, weightKg: 80, reps: 10, completed: false },
          ],
        },
      ],
    });

    const getControls = (doc: Document, rootEl: HTMLElement) => {
      const allBtns = Array.from(rootEl.querySelectorAll('button')) as HTMLButtonElement[];
      const statusEl = rootEl.querySelector('[data-testid="autosave-status"]');
      const weightPlusBtn = allBtns.find(
        (b) =>
          (b.textContent || '').trim() === '+' &&
          (b.parentElement?.textContent || '').includes('Вес:')
      );
      const repsPlusBtn = allBtns.find(
        (b) =>
          (b.textContent || '').trim() === '+' &&
          (b.parentElement?.textContent || '').includes('Повт:')
      );
      const set1Btn = rootEl.querySelector(
        'button[aria-label="Подход 1"]'
      ) as HTMLButtonElement | null;
      const finishBtn = allBtns.find((b) => (b.textContent || '').trim() === 'Готово');
      const findBodyButton = (label: string) =>
        Array.from(doc.body.querySelectorAll('button')).find((b) =>
          (b.textContent || '').includes(label)
        ) as HTMLButtonElement | undefined;

      return {
        statusEl,
        statusText: () => (statusEl?.textContent || '').trim(),
        weightPlusBtn,
        repsPlusBtn,
        set1Btn,
        finishBtn,
        findBodyButton,
      };
    };

    const runScenario = async (name: string, fn: () => Promise<string>) => {
      try {
        const details = await fn();
        results.push({ group, name, passed: true, details });
      } catch (err: any) {
        results.push({
          group,
          name,
          passed: false,
          details: err?.message || String(err),
        });
      }
    };

    // 1. Debounce 300 мс и переходы статусов «Сохранение…» -> «Сохранено»
    await runScenario(
      'Debounce 300 мс объединяет частые правки и корректно переключает статусы «Сохранение…» -> «Сохранено»',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);
        const origSaveDraft = StorageService.saveActiveDraft.bind(StorageService);
        const tracker: { saveCallsAfterMount: number } = { saveCallsAfterMount: 0 };

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 80 });
          const session = createTestSession();

          flushSyncFn(() => {
            root.render(
              React.createElement(ActiveWorkoutModal, {
                session,
                onSave: () => ({ ok: true, error: null }),
                onCancel: () => {},
              })
            );
          });
          await new Promise((r) => setTimeout(r, 25));

          const controls = getControls(ctx.dom.window.document, container);
          if (controls.statusText() !== 'Сохранено') {
            throw new Error(
              `После начальной синхронизации ожидался статус «Сохранено», получено: «${controls.statusText()}»`
            );
          }

          StorageService.saveActiveDraft = (draft: any) => {
            tracker.saveCallsAfterMount += 1;
            return origSaveDraft(draft);
          };

          if (!controls.weightPlusBtn || !controls.repsPlusBtn || !controls.set1Btn) {
            throw new Error('Не найдены элементы управления весом/повторениями/подходом');
          }

          // Серия из 4 быстрых изменений в пределах <50 мс
          flushSyncFn(() => controls.weightPlusBtn!.click()); // 80 -> 82.5
          flushSyncFn(() => controls.weightPlusBtn!.click()); // 82.5 -> 85
          flushSyncFn(() => controls.repsPlusBtn!.click()); // 10 -> 11
          flushSyncFn(() => controls.set1Btn!.click()); // set 1 completed = true

          if (!controls.statusText().includes('Сохранение…')) {
            throw new Error(
              `Во время debounce ожидался статус «Сохранение…», получено: «${controls.statusText()}»`
            );
          }
          if (Number(tracker.saveCallsAfterMount) !== 0) {
            throw new Error(
              `До истечения ${AUTOSAVE_DEBOUNCE_MS} мс не должно быть немедленной записи (вызовов: ${tracker.saveCallsAfterMount})`
            );
          }

          // Проверяем на середине окна (140 мс < 300 мс)
          await new Promise((r) => setTimeout(r, 140));
          if (Number(tracker.saveCallsAfterMount) !== 0 || !controls.statusText().includes('Сохранение…')) {
            throw new Error('На 140 мс debounce ещё не должен срабатывать');
          }

          // Ждём завершения debounce (+запас на таймер)
          await new Promise((r) => setTimeout(r, AUTOSAVE_DEBOUNCE_MS + 80));
          if (Number(tracker.saveCallsAfterMount) !== 1) {
            throw new Error(
              `Серия из 4 быстрых правок должна объединяться в 1 запись, фактически: ${tracker.saveCallsAfterMount}`
            );
          }
          if (controls.statusText() !== 'Сохранено') {
            throw new Error(
              `После завершения автосохранения ожидался статус «Сохранено», получено: «${controls.statusText()}»`
            );
          }

          const draft = StorageService.getActiveDraft();
          const savedSet = draft?.exercises?.[0]?.sets?.[0];
          if (!savedSet || savedSet.weightKg !== 85 || savedSet.reps !== 11 || !savedSet.completed) {
            throw new Error(
              `Ожидались итоговые значения (85 кг × 11, completed=true), получено: ${JSON.stringify(savedSet)}`
            );
          }

          return `4 правки объединены в 1 запись после ${AUTOSAVE_DEBOUNCE_MS} мс`;
        } finally {
          StorageService.saveActiveDraft = origSaveDraft;
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 30));
          ctx.cleanup();
        }
      }
    );

    // 2. Событие pagehide и размонтирование до истечения 300 мс не теряют последние правки
    await runScenario(
      'Событие pagehide и unmount до 300 мс синхронно сбрасывают pending-правки без потери данных',
      async () => {
        // 2А: немедленный сброс черновика по событию pagehide до истечения 300 мс
        {
          const ctx = setupReactDomTestEnv();
          const container = ctx.dom.window.document.getElementById('root')!;
          const root = createRootFn(container);

          try {
            ctx.store.set('form_schema_version_v1', '11');
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            const session = createTestSession();

            flushSyncFn(() => {
              root.render(
                React.createElement(ActiveWorkoutModal, {
                  session,
                  onSave: () => ({ ok: true, error: null }),
                  onCancel: () => {},
                })
              );
            });
            await new Promise((r) => setTimeout(r, 25));

            const controls = getControls(ctx.dom.window.document, container);
            flushSyncFn(() => controls.weightPlusBtn!.click()); // 80 -> 82.5
            flushSyncFn(() => controls.repsPlusBtn!.click()); // 10 -> 11

            if (!controls.statusText().includes('Сохранение…')) {
              throw new Error('Перед pagehide должен быть активен статус «Сохранение…»');
            }

            // Мгновенное событие pagehide до истечения 300 мс
            ctx.dom.window.dispatchEvent(new ctx.dom.window.Event('pagehide'));

            const draftAfterPageHide = StorageService.getActiveDraft();
            const savedSet = draftAfterPageHide?.exercises?.[0]?.sets?.[0];
            if (!savedSet || savedSet.weightKg !== 82.5 || savedSet.reps !== 11) {
              throw new Error(
                `При мгновенном pagehide потеряны последние правки: ${JSON.stringify(savedSet)}`
              );
            }
          } finally {
            try {
              flushSyncFn(() => root.unmount());
            } catch {
              // ignore
            }
            await new Promise((r) => setTimeout(r, 30));
            ctx.cleanup();
          }
        }

        // 2Б: прямое размонтирование компонента (unmount) до истечения 300 мс
        {
          const ctx = setupReactDomTestEnv();
          const container = ctx.dom.window.document.getElementById('root')!;
          const root = createRootFn(container);

          try {
            ctx.store.set('form_schema_version_v1', '11');
            StorageService.updateProfile({ age: 30, weightKg: 80 });
            const session = createTestSession();

            flushSyncFn(() => {
              root.render(
                React.createElement(ActiveWorkoutModal, {
                  session,
                  onSave: () => ({ ok: true, error: null }),
                  onCancel: () => {},
                })
              );
            });
            await new Promise((r) => setTimeout(r, 25));

            const controls = getControls(ctx.dom.window.document, container);
            flushSyncFn(() => controls.weightPlusBtn!.click()); // 80 -> 82.5
            flushSyncFn(() => controls.set1Btn!.click()); // completed = true

            // Размонтируем до истечения 300 мс
            flushSyncFn(() => root.unmount());

            const draftAfterUnmount = StorageService.getActiveDraft();
            const savedSet = draftAfterUnmount?.exercises?.[0]?.sets?.[0];
            if (!savedSet || savedSet.weightKg !== 82.5 || !savedSet.completed) {
              throw new Error(
                `При unmount до 300 мс потеряны изменения: ${JSON.stringify(savedSet)}`
              );
            }
          } finally {
            await new Promise((r) => setTimeout(r, AUTOSAVE_DEBOUNCE_MS + 60));
            ctx.cleanup();
          }
        }

        return 'Событие pagehide и unmount синхронно дозаписывают актуальный черновик';
      }
    );

    // 3. Завершение тренировки во время pending debounce сохраняет свежие данные и не воскрешает черновик
    await runScenario(
      'Завершение тренировки до 300 мс отменяет таймер, сохраняет актуальные правки в историю и не воскрешает черновик',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 80 });
          const session = createTestSession();

          flushSyncFn(() => {
            root.render(
              React.createElement(ActiveWorkoutModal, {
                session,
                onSave: (completed: any) => StorageService.saveWorkoutSession(completed),
                onCancel: () => {},
              })
            );
          });
          await new Promise((r) => setTimeout(r, 25));

          const controls = getControls(ctx.dom.window.document, container);
          flushSyncFn(() => controls.weightPlusBtn!.click()); // 80 -> 82.5
          flushSyncFn(() => controls.set1Btn!.click()); // set 1 completed

          if (!controls.statusText().includes('Сохранение…')) {
            throw new Error('Перед завершением должен быть pending-таймер («Сохранение…»)');
          }

          flushSyncFn(() => controls.finishBtn!.click());
          const confirmFinishBtn = controls.findBodyButton('Подтвердить и сохранить в историю');
          if (!confirmFinishBtn) {
            throw new Error('Кнопка «Подтвердить и сохранить в историю» не найдена');
          }
          flushSyncFn(() => confirmFinishBtn.click());

          const savedSessions = StorageService.getWorkoutSessions();
          const completed = savedSessions.find((s) => s.id === session.id);
          const completedSet = completed?.exercises?.[0]?.sets?.[0];
          if (!completedSet || completedSet.weightKg !== 82.5 || !completedSet.completed) {
            throw new Error(
              `Завершённая сессия не содержит последние pending-правки: ${JSON.stringify(completedSet)}`
            );
          }

          if (StorageService.getActiveDraft() !== null) {
            throw new Error('После сохранения завершённой тренировки черновик должен быть очищен');
          }

          // Ждём дольше 300 мс и убеждаемся, что старый таймер был отменён и не воскресил черновик
          await new Promise((r) => setTimeout(r, AUTOSAVE_DEBOUNCE_MS + 90));
          if (StorageService.getActiveDraft() !== null) {
            throw new Error('Отложенный таймер автосохранения воскресил черновик после завершения тренировки!');
          }

          return 'Таймер отменён, история получила правки, черновик не воскрешён после 390 мс';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 30));
          ctx.cleanup();
        }
      }
    );

    // 4. Ошибка сохранения: статус «Ошибка сохранения», alert и восстановление при повторе
    await runScenario(
      'При сбое saveActiveDraft отображается статус «Ошибка сохранения» с возможностью восстановления',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);
        const origSaveDraft = StorageService.saveActiveDraft.bind(StorageService);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 80 });
          const session = createTestSession();

          flushSyncFn(() => {
            root.render(
              React.createElement(ActiveWorkoutModal, {
                session,
                onSave: () => ({ ok: true, error: null }),
                onCancel: () => {},
              })
            );
          });
          await new Promise((r) => setTimeout(r, 25));

          const controls = getControls(ctx.dom.window.document, container);

          // Имитируем ошибку квоты памяти на следующее сохранение
          StorageService.saveActiveDraft = () => ({
            ok: false,
            error: 'Память устройства переполнена (тест ошибки).',
          });

          flushSyncFn(() => controls.repsPlusBtn!.click()); // 10 -> 11
          await new Promise((r) => setTimeout(r, AUTOSAVE_DEBOUNCE_MS + 80));

          if (!controls.statusText().includes('Ошибка сохранения')) {
            throw new Error(
              `При сбое сохранения ожидался статус «Ошибка сохранения», получено: «${controls.statusText()}»`
            );
          }
          const alertText = container.querySelector('[role="alert"]')?.textContent || '';
          if (!alertText.includes('Память устройства переполнена')) {
            throw new Error(`Ожидалось сообщение об ошибке в alert, получено: «${alertText}»`);
          }

          // Восстанавливаем запись и нажимаем на кнопку повтора «Ошибка сохранения»
          StorageService.saveActiveDraft = origSaveDraft;
          const retryBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').includes('Ошибка сохранения')
          ) as HTMLButtonElement | undefined;
          if (!retryBtn) {
            throw new Error('Кнопка повтора «Ошибка сохранения» не найдена');
          }
          flushSyncFn(() => retryBtn.click());

          if (controls.statusText() !== 'Сохранено') {
            throw new Error(
              `После успешного повтора ожидался статус «Сохранено», получено: «${controls.statusText()}»`
            );
          }
          if (StorageService.getActiveDraft()?.exercises?.[0]?.sets?.[0]?.reps !== 11) {
            throw new Error('После повторного сохранения актуальное значение reps=11 должно записаться');
          }

          return 'Ошибка сохранения корректно отображена и восстановлена в «Сохранено»';
        } finally {
          StorageService.saveActiveDraft = origSaveDraft;
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 30));
          ctx.cleanup();
        }
      }
    );

    // 5. Защита от гонок: новая правка во время записи ревизии 1 не позволяет статусу 1 затереть «Сохранение…»
    await runScenario(
      'Гонка записи: правка во время сохранения более старой ревизии не приводит к ложному статусу «Сохранено» и потере нового значения',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);
        const origSaveDraft = StorageService.saveActiveDraft.bind(StorageService);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 80 });
          const session = createTestSession();

          flushSyncFn(() => {
            root.render(
              React.createElement(ActiveWorkoutModal, {
                session,
                onSave: () => ({ ok: true, error: null }),
                onCancel: () => {},
              })
            );
          });
          await new Promise((r) => setTimeout(r, 25));

          const controls = getControls(ctx.dom.window.document, container);
          const raceState = { interceptedFirstWrite: false };
          const savedSnapshots: Array<{ weightKg: number; reps: number }> = [];

          StorageService.saveActiveDraft = (draft: any) => {
            const set0 = draft?.exercises?.[0]?.sets?.[0];
            savedSnapshots.push({ weightKg: set0?.weightKg, reps: set0?.reps });
            if (!raceState.interceptedFirstWrite) {
              raceState.interceptedFirstWrite = true;
              // Имитируем поступление более свежей правки пока завершается запись ревизии 1
              controls.repsPlusBtn!.click(); // 10 -> 11 (rev 2)
            }
            return origSaveDraft(draft);
          };

          flushSyncFn(() => controls.weightPlusBtn!.click()); // 80 -> 82.5 (rev 1)

          // Ждём срабатывания таймера ревизии 1, но до срабатывания таймера ревизии 2
          await new Promise((r) => setTimeout(r, AUTOSAVE_DEBOUNCE_MS + 60));

          if (!raceState.interceptedFirstWrite) {
            throw new Error('Ожидалась запись ревизии 1');
          }
          if (!controls.statusText().includes('Сохранение…')) {
            throw new Error(
              `Пока ревизия 2 не сохранена, старая запись не имеет права ставить «Сохранено» (получено: «${controls.statusText()}»)`
            );
          }

          // Ждём завершения debounce ревизии 2
          await new Promise((r) => setTimeout(r, AUTOSAVE_DEBOUNCE_MS + 80));

          if (controls.statusText() !== 'Сохранено') {
            throw new Error(
              `После записи ревизии 2 ожидался статус «Сохранено», получено: «${controls.statusText()}»`
            );
          }

          const finalSet = StorageService.getActiveDraft()?.exercises?.[0]?.sets?.[0];
          if (!finalSet || finalSet.weightKg !== 82.5 || finalSet.reps !== 11) {
            throw new Error(
              `Финальный черновик должен содержать оба обновления (82.5 кг × 11), получено: ${JSON.stringify(finalSet)}`
            );
          }

          return `Перехвачена гонка rev1->rev2: финально сохранено ${finalSet.weightKg} кг × ${finalSet.reps}`;
        } finally {
          StorageService.saveActiveDraft = origSaveDraft;
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 30));
          ctx.cleanup();
        }
      }
    );

    // 6. Упражнение с отягощением без истории и без данных уровня: отображает «Подберите вес», не подставляет 0, сохраняет введённый вес и переносит в следующую тренировку
    await runScenario(
      'Упражнение с отягощением без истории показывает «Подберите вес», позволяет задать вес, сохраняет в черновике и подставляет при повторном запуске',
      async () => {
        const { resolveInitialExerciseSets } = await import('../../services/storage');
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 80 });

          const initialSets = resolveInitialExerciseSets({
            exerciseName: 'Жим гантелей лёжа',
            exerciseId: 'dumbbell_bench_press_flat',
            targetMuscle: 'chest_mid',
            requiredEquipment: 'dumbbells_adjustable',
            setsCount: 2,
            defaultReps: 10,
            isBodyweight: false,
          });
          if (initialSets.some((s) => s.weightKg !== null)) {
            throw new Error(`Ожидался weightKg=null без истории, получено: ${JSON.stringify(initialSets)}`);
          }

          const sessionNoHist = {
            id: `sess_weighted_no_hist_${Date.now()}`,
            name: 'Грудь без истории',
            date: formatLocalIsoDate(new Date()),
            startTime: '12:00',
            durationMinutes: 0,
            totalVolumeKg: 0,
            completedSets: 0,
            status: 'in_progress' as const,
            exercises: [
              {
                id: 'ex_w_1',
                exerciseId: 'dumbbell_bench_press_flat',
                name: 'Жим гантелей лёжа',
                targetMuscle: 'chest' as const,
                isBodyweight: false,
                requiredEquipment: 'dumbbells_adjustable' as const,
                restSeconds: 90,
                sets: initialSets,
              },
            ],
          };

          flushSyncFn(() => {
            root.render(
              React.createElement(ActiveWorkoutModal, {
                session: sessionNoHist,
                onSave: (completed: any) => StorageService.saveWorkoutSession(completed),
                onCancel: () => {},
              })
            );
          });
          await new Promise((r) => setTimeout(r, 25));

          const card = container.querySelector('[data-testid="exercise-card-0"]');
          if (!card) throw new Error('Карточка упражнения не найдена');
          const gaugeText = card.querySelector('[data-testid="weight-gauge-0"]')?.textContent || '';
          if (!gaugeText.includes('Подберите вес') || gaugeText.includes('0 кг')) {
            throw new Error(`Без истории ожидалось «Подберите вес», получено: «${gaugeText}»`);
          }

          // Открываем модалку редактирования: поле веса должно быть пустым, а изменение только повторов не должно сбрасывать null в 0
          const gaugeBtn = card.querySelector('button[data-testid="weight-gauge-0"]') as HTMLButtonElement | null;
          if (!gaugeBtn) throw new Error('Кнопка редактирования веса не найдена');
          flushSyncFn(() => gaugeBtn.click());

          const doc = ctx.dom.window.document;
          const modalInput = doc.body.querySelector('input[type="number"]') as HTMLInputElement | null;
          if (!modalInput) throw new Error('Поле ввода веса в модальном окне не найдено');
          if (modalInput.value !== '') {
            throw new Error(`Поле ввода веса без истории должно открываться пустым, получено: «${modalInput.value}»`);
          }

          const modalPlus1Rep = Array.from(doc.body.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === '+1'
          ) as HTMLButtonElement | undefined;
          const modalSaveBtn = Array.from(doc.body.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Сохранить'
          ) as HTMLButtonElement | undefined;
          if (!modalPlus1Rep || !modalSaveBtn) throw new Error('Не найдены кнопки +1/Сохранить в модалке');
          flushSyncFn(() => modalPlus1Rep.click());
          flushSyncFn(() => modalSaveBtn.click());

          const afterRepsOnlyGauge = card.querySelector('[data-testid="weight-gauge-0"]')?.textContent || '';
          if (!afterRepsOnlyGauge.includes('Подберите вес')) {
            throw new Error(`После изменения только повторов вес должен оставаться «Подберите вес», получено: «${afterRepsOnlyGauge}»`);
          }

          // Вводим рабочий вес 24 кг через модалку
          flushSyncFn(() => gaugeBtn.click());
          const modalInput2 = doc.body.querySelector('input[type="number"]') as HTMLInputElement | null;
          const modalSaveBtn2 = Array.from(doc.body.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Сохранить'
          ) as HTMLButtonElement | undefined;
          if (!modalInput2 || !modalSaveBtn2) throw new Error('Не найдены input/Сохранить при повторном открытии');

          const nativeInputSetter = Object.getOwnPropertyDescriptor(
            ctx.dom.window.HTMLInputElement.prototype,
            'value'
          )?.set;
          nativeInputSetter?.call(modalInput2, '24');
          flushSyncFn(() => {
            modalInput2.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
            modalInput2.dispatchEvent(new ctx.dom.window.Event('change', { bubbles: true }));
          });
          flushSyncFn(() => modalSaveBtn2.click());

          // Сбрасываем/завершаем через unmount и повторно открываем черновик
          flushSyncFn(() => root.unmount());
          const restoredDraft = StorageService.getActiveDraft();
          if (!restoredDraft || restoredDraft.exercises[0].sets[0].weightKg !== 24) {
            throw new Error(`В черновике должен сохраниться вес 24 кг, получено: ${JSON.stringify(restoredDraft?.exercises?.[0]?.sets?.[0])}`);
          }

          const root2 = createRootFn(container);
          try {
            flushSyncFn(() => {
              root2.render(
                React.createElement(ActiveWorkoutModal, {
                  session: restoredDraft,
                  onSave: (completed: any) => StorageService.saveWorkoutSession(completed),
                  onCancel: () => {},
                  isRestoredDraft: true,
                })
              );
            });
            await new Promise((r) => setTimeout(r, 25));

            const restoredGauge = container.querySelector('[data-testid="weight-gauge-0"]')?.textContent || '';
            if (!restoredGauge.includes('24')) {
              throw new Error(`После восстановления черновика ожидалось 24 кг, получено: «${restoredGauge}»`);
            }

            // Отмечаем подход выполненным и завершаем тренировку
            const controls2 = getControls(ctx.dom.window.document, container);
            flushSyncFn(() => controls2.set1Btn!.click());
            flushSyncFn(() => controls2.finishBtn!.click());
            const confirmFinishBtn = controls2.findBodyButton('Подтвердить и сохранить в историю');
            if (!confirmFinishBtn) throw new Error('Не найдена кнопка подтверждения завершения');
            flushSyncFn(() => confirmFinishBtn.click());

            // Следующая тренировка обязана автоматически подставить сохранённые 24 кг
            const nextWorkoutSets = resolveInitialExerciseSets({
              exerciseName: 'Жим гантелей лёжа',
              exerciseId: 'dumbbell_bench_press_flat',
              targetMuscle: 'chest_mid',
              requiredEquipment: 'dumbbells_adjustable',
              setsCount: 3,
              defaultReps: 10,
              isBodyweight: false,
            });
            if (!nextWorkoutSets.every((s) => s.weightKg === 24)) {
              throw new Error(`На следующей тренировке ожидалось 24 кг, получено: ${nextWorkoutSets.map((s) => s.weightKg).join(',')}`);
            }
          } finally {
            try {
              flushSyncFn(() => root2.unmount());
            } catch {
              // ignore
            }
          }

          return 'Вес без истории отображается как «Подберите вес», вводится вручную, переживает рестарт черновика и подставляется в следующую тренировку';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 30));
          ctx.cleanup();
        }
      }
    );

    // 7. Bodyweight-only vs isBodyweight с доп. весом (pullup_bar): отображение, скрытие +/- веса, сохранение повторов и подходов
    await runScenario(
      'Упражнения только с собственным весом блокируют вес и скрывают +/-, а упражнения с isBodyweight: true на турнике допускают доп. вес (классификация не по названию)',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 76 });

          const sessionMixed = {
            id: `sess_bw_mix_${Date.now()}`,
            name: 'Смешанный тест',
            date: formatLocalIsoDate(new Date()),
            startTime: '12:00',
            durationMinutes: 0,
            totalVolumeKg: 0,
            completedSets: 0,
            status: 'in_progress' as const,
            exercises: [
              // Индекс 0: strictly bodyweight-only, намеренно с «обманным» именем (проверяем, что тип берётся из характеристик, а не имени)
              {
                id: 'ex_bw_only',
                exerciseId: 'pushups_classic',
                name: 'Тестовое движение со штангой в названии',
                targetMuscle: 'chest' as const,
                isBodyweight: true,
                requiredEquipment: 'bodyweight' as const,
                restSeconds: 60,
                sets: [
                  { setNumber: 1, weightKg: 0, reps: 15, completed: false },
                  { setNumber: 2, weightKg: 0, reps: 15, completed: false },
                ],
              },
              // Индекс 1: isBodyweight: true, но requiredEquipment: 'pullup_bar' (допускает доп. вес!)
              {
                id: 'ex_bw_weighted',
                exerciseId: 'pullups_classic',
                name: 'Тестовое движение X',
                targetMuscle: 'lats' as const,
                isBodyweight: true,
                requiredEquipment: 'pullup_bar' as const,
                restSeconds: 90,
                sets: [
                  { setNumber: 1, weightKg: null, reps: 8, completed: false },
                ],
              },
            ],
          };

          flushSyncFn(() => {
            root.render(
              React.createElement(ActiveWorkoutModal, {
                session: sessionMixed,
                onSave: () => ({ ok: true, error: null }),
                onCancel: () => {},
              })
            );
          });
          await new Promise((r) => setTimeout(r, 25));

          // Проверка карточки 0: strictly bodyweight-only
          const card0 = container.querySelector('[data-testid="exercise-card-0"]');
          if (!card0) throw new Error('Карточка bodyweight-only не найдена');
          const gauge0 = card0.querySelector('[data-testid="weight-gauge-0"]');
          const bwLabel0 = card0.querySelector('[data-testid="bodyweight-only-label-0"]');
          if (!gauge0 || !(gauge0.textContent || '').includes('Собственный вес')) {
            throw new Error(`На датчике bodyweight-only ожидалось «Собственный вес», получено: «${gauge0?.textContent}»`);
          }
          if (!bwLabel0 || !(bwLabel0.textContent || '').includes('Собственный вес')) {
            throw new Error(`В панели bodyweight-only ожидалось «Собственный вес», получено: «${bwLabel0?.textContent}»`);
          }
          if (gauge0.tagName === 'BUTTON') {
            throw new Error('Датчик bodyweight-only не должен открывать редактирование веса');
          }
          const card0Buttons = Array.from(card0.querySelectorAll('button'));
          if (
            card0Buttons.some(
              (b) =>
                b.getAttribute('aria-label') === 'Уменьшить вес' ||
                b.getAttribute('aria-label') === 'Увеличить вес'
            )
          ) {
            throw new Error('Кнопки + и - для веса должны быть полностью скрыты у bodyweight-only упражнения');
          }

          // Повторения и добавление подхода у bodyweight-only обязаны работать
          const repsPlus0 = card0Buttons.find(
            (b) =>
              (b.textContent || '').trim() === '+' &&
              (b.parentElement?.textContent || '').includes('Повт:')
          );
          const addSet0 = card0Buttons.find((b) => (b.textContent || '').includes('Сет'));
          if (!repsPlus0 || !addSet0) throw new Error('Кнопки повторений или добавления сета не найдены у bodyweight-only');
          flushSyncFn(() => repsPlus0.click()); // 15 -> 16
          flushSyncFn(() => addSet0.click()); // 2 -> 3 подхода

          // Проверка карточки 1: isBodyweight: true + pullup_bar -> вес не заблокирован!
          const card1 = container.querySelector('[data-testid="exercise-card-1"]');
          if (!card1) throw new Error('Карточка pullup_bar не найдена');
          const gauge1 = card1.querySelector('[data-testid="weight-gauge-1"]') as HTMLButtonElement | null;
          if (!gauge1 || !(gauge1.textContent || '').includes('Подберите вес')) {
            throw new Error(`Для упражнения на турнике без истории ожидалось «Подберите вес», получено: «${gauge1?.textContent}»`);
          }
          if (gauge1.tagName !== 'BUTTON') {
            throw new Error('Для упражнения на турнике датчик веса должен быть кликабельным');
          }
          const weightPlus1 = Array.from(card1.querySelectorAll('button')).find(
            (b) => b.getAttribute('aria-label') === 'Увеличить вес'
          ) as HTMLButtonElement | undefined;
          const weightMinus1 = Array.from(card1.querySelectorAll('button')).find(
            (b) => b.getAttribute('aria-label') === 'Уменьшить вес'
          ) as HTMLButtonElement | undefined;
          if (!weightPlus1 || !weightMinus1) {
            throw new Error('Кнопки +/- веса должны быть доступны для упражнения с isBodyweight: true и pullup_bar');
          }

          // Проверяем ввод дополнительного веса 15 кг через модалку + уменьшение кнопкой «-» (15 -> 12.5)
          flushSyncFn(() => gauge1.click());
          const doc = ctx.dom.window.document;
          const modalInput = doc.body.querySelector('input[type="number"]') as HTMLInputElement | null;
          const modalSave = Array.from(doc.body.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Сохранить'
          ) as HTMLButtonElement | undefined;
          if (!modalInput || !modalSave) {
            throw new Error('Модалка редактирования веса не открылась для pullup_bar');
          }
          const nativeSetter = Object.getOwnPropertyDescriptor(
            ctx.dom.window.HTMLInputElement.prototype,
            'value'
          )?.set;
          nativeSetter?.call(modalInput, '15');
          flushSyncFn(() => {
            modalInput.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
            modalInput.dispatchEvent(new ctx.dom.window.Event('change', { bubbles: true }));
          });
          flushSyncFn(() => modalSave.click());
          flushSyncFn(() => weightMinus1.click()); // 15 -> 12.5

          // Размонтируем (синхронный flush черновика) и проверяем сохранённый черновик
          flushSyncFn(() => root.unmount());
          const savedDraft = StorageService.getActiveDraft();
          const ex0Sets = savedDraft?.exercises?.[0]?.sets;
          const ex1Sets = savedDraft?.exercises?.[1]?.sets;

          if (!ex0Sets || ex0Sets.length !== 3 || ex0Sets[0].reps !== 16 || ex0Sets.some((s) => s.weightKg !== 0)) {
            throw new Error(`Bodyweight-only должен сохранить 3 подхода, reps=16 и weightKg=0, получено: ${JSON.stringify(ex0Sets)}`);
          }
          if (!ex1Sets || ex1Sets[0].weightKg !== 12.5) {
            throw new Error(`Упражнение с pullup_bar должно сохранить дополнительный вес 12.5 кг, получено: ${JSON.stringify(ex1Sets)}`);
          }

          return 'Bodyweight-only скрывает кнопки веса и редактирует повторы/подходы; pullup_bar с isBodyweight=true позволяет задать доп. вес';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 30));
          ctx.cleanup();
        }
      }
    );
  } finally {
    if (prevSkipAnimations !== undefined) {
      const { MotionGlobalConfig } = await import('framer-motion');
      MotionGlobalConfig.skipAnimations = prevSkipAnimations;
    }
    console.error = originalConsoleError;
  }

  return results;
}

export async function runWorkoutsTabUxTests(): Promise<TestCaseResult[]> {
  const group = 'WorkoutsTab UX';
  const results: TestCaseResult[] = [];

  const originalConsoleError = console.error;
  let prevSkipAnimations: boolean | undefined;
  let prevSkipMotion: boolean | undefined;

  try {
    console.error = () => {};
    const envInit = setupReactDomTestEnv();
    let WorkoutsTab: any;
    let createRootFn: any;
    let flushSyncFn: any;

    try {
      const [{ createRoot, flushSync }, fm, mr, mod] = await Promise.all([
        getReactDomHelpers(),
        import('framer-motion'),
        import('motion/react'),
        import('../../components/WorkoutsTab'),
      ]);
      createRootFn = createRoot;
      flushSyncFn = flushSync;
      prevSkipAnimations = fm.MotionGlobalConfig.skipAnimations;
      prevSkipMotion = mr.MotionGlobalConfig.skipAnimations;
      fm.MotionGlobalConfig.skipAnimations = true;
      mr.MotionGlobalConfig.skipAnimations = true;
      WorkoutsTab = mod.WorkoutsTab;
    } finally {
      await new Promise((r) => setTimeout(r, 20));
      envInit.cleanup();
    }

    const noop = () => {};
    const makeProgram = (id: string, name: string, status: 'active' | 'paused' | 'archived' | 'completed') => ({
      id,
      name,
      description: 'Тестовая программа',
      goal: 'Сила',
      daysPerWeek: 3,
      status,
      direction: 'programs' as const,
      createdAt: '2026-11-01',
      workouts: [
        {
          id: `${id}_day_1`,
          dayName: 'День 1: Грудь и спина',
          targetMuscleGroups: ['chest', 'lats'] as any,
          estimatedDuration: 45,
          exercises: [
            {
              exerciseId: 'barbell_bench_press_flat',
              name: 'Жим штанги лёжа',
              targetMuscle: 'chest' as const,
              isBodyweight: false,
              sets: 4,
              reps: 8,
              targetWeight: 80,
              restSeconds: 90,
            },
          ],
        },
      ],
    });

    const runScenario = async (name: string, fn: () => Promise<string>) => {
      try {
        const details = await fn();
        results.push({ group, name, passed: true, details });
      } catch (err: any) {
        results.push({
          group,
          name,
          passed: false,
          details: err?.message || String(err),
        });
      }
    };

    // 1. Главный экран содержит 4 ключевых блока без «Двух векторов», а действия запуска/создания/генерации работают
    await runScenario(
      'Главный экран показывает Сегодняшний план, Создать, Сгенерировать и Мои программы без «Двух векторов»',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        let createClicks = 0;
        let generateClicks = 0;
        let startedArgs: any[] = [];

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ age: 30, weightKg: 80 });
          const activeProg = makeProgram('prog_active_1', 'Силовой базовый цикл', 'active');

          flushSyncFn(() => {
            root.render(
              React.createElement(WorkoutsTab, {
                programs: [activeProg],
                sessions: [],
                weeklySchedule: [],
                onStartProgramWorkout: (...args: any[]) => {
                  startedArgs = args;
                },
                onStartCustomQuickWorkout: noop,
                onCreateProgram: () => {
                  createClicks += 1;
                },
                onGenerateProgram: () => {
                  generateClicks += 1;
                },
                onEditProgram: noop,
                onDuplicateProgram: noop,
                onDeleteProgram: noop,
                onDeleteSession: noop,
              })
            );
          });
          await new Promise((r) => setTimeout(r, 20));

          const text = container.textContent || '';
          if (
            text.includes('Два вектора подготовки') ||
            text.includes('Выбор вектора') ||
            text.includes('Направление 1')
          ) {
            throw new Error('Экран выбора направлений должен быть полностью убран из раздела «Тренировки»');
          }

          if (
            !text.includes('Сегодняшний план') ||
            !text.includes('День 1: Грудь и спина') ||
            !text.includes('1 упр.') ||
            !text.includes('~45 мин') ||
            !text.includes('Создать программу') ||
            !text.includes('Сгенерировать программу') ||
            !text.includes('Мои программы (1)') ||
            !text.includes('Дни тренировок (1)')
          ) {
            throw new Error('На главном экране должны отображаться все 4 блока и детали плана на сегодня');
          }

          const buttons = Array.from(container.querySelectorAll('button'));
          const createBtn = buttons.find((b) => (b.textContent || '').includes('Создать программу'));
          const generateBtn = buttons.find((b) => (b.textContent || '').includes('Сгенерировать программу'));
          const startBtn = buttons.find((b) => (b.textContent || '').trim() === 'Начать тренировку');

          if (!createBtn || !generateBtn || !startBtn) {
            throw new Error('Ожидались кнопки «Создать программу», «Сгенерировать программу» и «Начать тренировку»');
          }

          flushSyncFn(() => createBtn.click());
          flushSyncFn(() => generateBtn.click());
          if (createClicks !== 1 || generateClicks !== 1) {
            throw new Error('Кнопки «Создать программу» и «Сгенерировать программу» должны вызывать свои обработчики');
          }

          // Клик по «Начать тренировку» открывает окно предпросмотра с Safety Guard, откуда запускается сессия
          flushSyncFn(() => startBtn.click());
          const dialog = ctx.dom.window.document.body.querySelector('[role="dialog"]');
          const modalStartBtn = dialog
            ? Array.from(dialog.querySelectorAll('button')).find((b) =>
                (b.textContent || '').includes('Начать тренировку')
              )
            : null;
          if (!dialog || !modalStartBtn) {
            throw new Error('После нажатия «Начать тренировку» должно открываться окно предпросмотра');
          }
          flushSyncFn(() => (modalStartBtn as HTMLButtonElement).click());
          if (startedArgs[2] !== 'prog_active_1') {
            throw new Error('Подтверждение старта должно запускать тренировку активной программы');
          }

          return 'Все 4 блока отображаются чисто, направления скрыты, старт и конструктор/генератор работают';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 20));
          ctx.cleanup();
        }
      }
    );

    // 2. День отдыха и пустое состояние плана корректно отображаются в блоке «Сегодняшний план»
    await runScenario(
      'День отдыха и отсутствие программы корректно отображаются в «Сегодняшний план»',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          const pausedProg = makeProgram('prog_paused_only', 'Старая пауза', 'paused');
          const currentDow = (new Date().getDay() + 6) % 7;
          const restSchedule = Array.from({ length: 7 }, (_, i) => ({
            dayOfWeek: i,
            activities:
              i === currentDow
                ? [
                    {
                      id: 'rest_today',
                      sportType: 'rest' as const,
                      title: 'День отдыха и суперкомпенсации',
                      notes: 'Восстановление и сон',
                    },
                  ]
                : [],
          }));

          // 2a. День отдыха по расписанию
          flushSyncFn(() => {
            root.render(
              React.createElement(WorkoutsTab, {
                programs: [pausedProg],
                sessions: [],
                weeklySchedule: restSchedule,
                onStartProgramWorkout: noop,
                onStartCustomQuickWorkout: noop,
                onCreateProgram: noop,
                onGenerateProgram: noop,
                onEditProgram: noop,
                onDuplicateProgram: noop,
                onDeleteProgram: noop,
                onDeleteSession: noop,
              })
            );
          });
          await new Promise((r) => setTimeout(r, 20));

          const restText = container.textContent || '';
          if (!restText.includes('Сегодня день отдыха')) {
            throw new Error('При дне отдыха в расписании должен отображаться блок «Сегодня день отдыха»');
          }
          if (!restText.includes('Мои программы (1)')) {
            throw new Error('Сохранённая программа на паузе должна оставаться доступной в «Мои программы»');
          }

          // 2b. Без активной программы и без расписания показывается пустое состояние плана
          flushSyncFn(() => {
            root.render(
              React.createElement(WorkoutsTab, {
                programs: [pausedProg],
                sessions: [],
                weeklySchedule: [],
                onStartProgramWorkout: noop,
                onStartCustomQuickWorkout: noop,
                onCreateProgram: noop,
                onGenerateProgram: noop,
                onEditProgram: noop,
                onDuplicateProgram: noop,
                onDeleteProgram: noop,
                onDeleteSession: noop,
              })
            );
          });
          await new Promise((r) => setTimeout(r, 20));

          const emptyPlanText = container.textContent || '';
          if (!emptyPlanText.includes('На сегодня тренировка не запланирована')) {
            throw new Error('Без активной программы и расписания должно показываться пустое состояние плана');
          }

          return 'День отдыха и пустое состояние «Сегодняшний план» отрабатывают корректно';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 20));
          ctx.cleanup();
        }
      }
    );

    // 3. Пустой фильтр и переключение программ в «Мои программы»
    await runScenario(
      'Пустой фильтр («Архив (0)») и переключение между программами в «Мои программы» работают корректно',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          const activeProg = makeProgram('prog_filter_1', 'Единственная активная', 'active');
          const pausedProg = makeProgram('prog_filter_2', 'Вторая программа', 'paused');

          flushSyncFn(() => {
            root.render(
              React.createElement(WorkoutsTab, {
                programs: [activeProg, pausedProg],
                sessions: [],
                weeklySchedule: [],
                onStartProgramWorkout: noop,
                onStartCustomQuickWorkout: noop,
                onCreateProgram: noop,
                onGenerateProgram: noop,
                onEditProgram: noop,
                onDuplicateProgram: noop,
                onDeleteProgram: noop,
                onDeleteSession: noop,
              })
            );
          });
          await new Promise((r) => setTimeout(r, 20));

          const archiveFilterBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').includes('Архив')
          );
          if (!archiveFilterBtn) {
            throw new Error('Кнопка фильтра «Архив» не найдена');
          }

          flushSyncFn(() => archiveFilterBtn.click());

          const textAfterFilter = container.textContent || '';
          if (!textAfterFilter.includes('Нет программ со статусом «В архиве»')) {
            throw new Error('При пустом фильтре должно отображаться сообщение пустого состояния');
          }
          const manageBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').trim() === 'Управление'
          );
          if (manageBtn || textAfterFilter.includes('Дни тренировок (1)')) {
            throw new Error('При пустом filteredPrograms не должна отображаться выбранная программа из общего списка');
          }

          const resetFilterBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').includes('Показать все (2)')
          );
          if (!resetFilterBtn) {
            throw new Error('Кнопка «Показать все (2)» не найдена');
          }
          flushSyncFn(() => resetFilterBtn.click());

          const restoredText = container.textContent || '';
          if (!restoredText.includes('Дни тренировок (1)') || !restoredText.includes('Единственная активная')) {
            throw new Error('После сброса фильтра программа из списка должна восстановиться');
          }

          // Переключение на свёрнутую вторую программу открывает её баннер статуса «На паузе»
          const secondProgramHeading = Array.from(container.querySelectorAll('h3')).find((el) =>
            (el.textContent || '').trim() === 'Вторая программа'
          );
          if (!secondProgramHeading) {
            throw new Error('Вторая программа должна отображаться в списке');
          }
          flushSyncFn(() => (secondProgramHeading as HTMLElement).click());

          const switchedText = container.textContent || '';
          if (!switchedText.includes('Возобновить')) {
            throw new Error('Выбор второй программы на паузе должен раскрывать её действия («Возобновить»)');
          }

          return 'Пустой фильтр скрывает карточку, «Показать все» восстанавливает список, переключение программ работает';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 20));
          ctx.cleanup();
        }
      }
    );
  } finally {
    if (prevSkipAnimations !== undefined) {
      const { MotionGlobalConfig } = await import('framer-motion');
      MotionGlobalConfig.skipAnimations = prevSkipAnimations;
    }
    if (prevSkipMotion !== undefined) {
      const { MotionGlobalConfig } = await import('motion/react');
      MotionGlobalConfig.skipAnimations = prevSkipMotion;
    }
    console.error = originalConsoleError;
  }

  return results;
}

export async function runFullCatalogCodeSplittingTests(): Promise<TestCaseResult[]> {
  const group = 'Catalog Code Splitting';
  const results: TestCaseResult[] = [];
  const originalConsoleError = console.error;

  const {
    createFullExerciseCatalogLoader,
    loadFullExerciseCatalog,
    isFullExerciseCatalogLoaded,
    getCachedFullExerciseCatalog,
    resetFullExerciseCatalogCacheForTests,
    UNIFIED_BUILTIN_CATALOG,
  } = await import('../catalog');

  const runScenario = async (name: string, fn: () => Promise<string>) => {
    try {
      const details = await fn();
      results.push({ group, name, passed: true, details });
    } catch (err: any) {
      results.push({
        group,
        name,
        passed: false,
        details: err?.message || String(err),
      });
    }
  };

  try {
    console.error = () => {};

    // 1. Успешная динамическая загрузка, регистрация в едином каталоге и поиск/фильтрация в ExerciseLibraryView
    await runScenario(
      'Успешная динамическая загрузка полного каталога, регистрация и сохранение поиска/фильтрации в UI',
      async () => {
        resetFullExerciseCatalogCacheForTests();
        if (isFullExerciseCatalogLoaded() || getCachedFullExerciseCatalog() !== null) {
          throw new Error('После сброса кэша полный каталог не должен считаться загруженным');
        }

        const envInit = setupReactDomTestEnv();
        let ExerciseLibraryView: any;
        let createRootFn: any;
        let flushSyncFn: any;

        try {
          const [{ createRoot, flushSync }, mod] = await Promise.all([
            getReactDomHelpers(),
            import('../../components/ExerciseLibraryView'),
          ]);
          createRootFn = createRoot;
          flushSyncFn = flushSync;
          ExerciseLibraryView = mod.ExerciseLibraryView;
        } finally {
          await new Promise((r) => setTimeout(r, 15));
          envInit.cleanup();
        }

        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');

          flushSyncFn(() => {
            root.render(React.createElement(ExerciseLibraryView, {}));
          });

          // Ждём завершения асинхронного dynamic import полного каталога
          await new Promise((r) => setTimeout(r, 40));

          if (!isFullExerciseCatalogLoaded()) {
            throw new Error('После открытия ExerciseLibraryView полный каталог должен быть загружен');
          }
          if (UNIFIED_BUILTIN_CATALOG.length < 198) {
            throw new Error(
              `Единый каталог после догрузки должен содержать >= 198 упр., сейчас: ${UNIFIED_BUILTIN_CATALOG.length}`
            );
          }

          const searchInput = container.querySelector('input[type="text"]') as HTMLInputElement | null;
          if (!searchInput) {
            throw new Error('Поле поиска в ExerciseLibraryView не найдено');
          }
          const setNativeVal = Object.getOwnPropertyDescriptor(
            ctx.dom.window.HTMLInputElement.prototype,
            'value'
          )!.set!;
          setNativeVal.call(searchInput, 'Приседания со штангой');
          flushSyncFn(() => {
            searchInput.dispatchEvent(new ctx.dom.window.Event('input', { bubbles: true }));
          });

          const text = container.textContent || '';
          if (!text.includes('Приседания со штангой')) {
            throw new Error('Поиск по динамически загруженному каталогу не находит «Приседания со штангой»');
          }

          return `Загружено ${UNIFIED_BUILTIN_CATALOG.length} упражнений; поиск и фильтрация работают корректно`;
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 2. Повторное использование загруженного каталога без повторных dynamic import() вызовов
    await runScenario(
      'Повторное использование загруженного каталога: кэш, дедупликация и отсутствие повторной загрузки UI',
      async () => {
        let importCalls = 0;
        const mockSample = [
          {
            id: 'test_ex_cache_1',
            name: 'Тестовый жим',
            nameEn: 'Test Press',
            categoryKey: 'chest' as const,
            categoryNameRu: 'Грудь',
            subCategory: 'База',
            primaryMuscle: 'chest' as const,
            secondaryMuscles: [],
            isBodyweight: false,
            requiredEquipment: 'barbell' as const,
            equipmentNameRu: 'Штанга',
            location: 'gym' as const,
            difficulty: 'Средний' as const,
            type: 'Силовое' as const,
            homeFriendly: false,
            defaultSets: 3,
            defaultReps: 10,
            defaultWeight: 60,
            defaultRestSeconds: 90,
            technique: 'Техника',
            alternatives: [],
          },
        ];

        const loader = createFullExerciseCatalogLoader(async () => {
          importCalls += 1;
          await new Promise((r) => setTimeout(r, 10));
          return mockSample;
        });

        // Два параллельных вызова + третий последовательный -> ровно 1 импорт
        const [res1, res2] = await Promise.all([loader.load(), loader.load()]);
        const res3 = await loader.load();

        if (importCalls !== 1) {
          throw new Error(`Ожидался ровно 1 вызов импорта, выполнено: ${importCalls}`);
        }
        if (res1 !== res2 || res2 !== res3 || res1.length !== 1) {
          throw new Error('Кэшированный каталог должен возвращать один и тот же массив упражнений');
        }

        // Проверяем повторное открытие ExerciseLibraryView без повторного вызова StorageService.loadAllExercises
        await loadFullExerciseCatalog();
        let uiLoadCalls = 0;
        const origLoadAll = StorageService.loadAllExercises.bind(StorageService);
        (StorageService as any).loadAllExercises = async () => {
          uiLoadCalls += 1;
          return origLoadAll();
        };

        const envInit = setupReactDomTestEnv();
        let ExerciseLibraryView: any;
        let createRootFn: any;
        let flushSyncFn: any;
        try {
          const [{ createRoot, flushSync }, mod] = await Promise.all([
            getReactDomHelpers(),
            import('../../components/ExerciseLibraryView'),
          ]);
          createRootFn = createRoot;
          flushSyncFn = flushSync;
          ExerciseLibraryView = mod.ExerciseLibraryView;
        } finally {
          await new Promise((r) => setTimeout(r, 15));
          envInit.cleanup();
        }

        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        let activeRoot = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');

          flushSyncFn(() => {
            activeRoot.render(React.createElement(ExerciseLibraryView, {}));
          });
          flushSyncFn(() => activeRoot.unmount());

          activeRoot = createRootFn(container);
          flushSyncFn(() => {
            activeRoot.render(React.createElement(ExerciseLibraryView, {}));
          });

          if (uiLoadCalls !== 0) {
            throw new Error(
              `При повторном открытии ExerciseLibraryView не должен вызывать loadAllExercises (${uiLoadCalls})`
            );
          }
          const text = container.textContent || '';
          if (text.includes('Загрузка полного каталога') || !text.includes('Жим штанги')) {
            throw new Error('При повторном открытии каталог должен сразу отображаться из кэша');
          }

          return 'Параллельные и повторные открытия переиспользуют кэш без лишнего импорта';
        } finally {
          (StorageService as any).loadAllExercises = origLoadAll;
          try {
            flushSyncFn(() => activeRoot.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 3. Обработка ошибки импорта и восстановление при повторной попытке
    await runScenario(
      'Обработка ошибки динамического импорта: корректный alert в UI и восстановление по «Повторить»',
      async () => {
        let shouldFail = true;
        let attempts = 0;
        const loader = createFullExerciseCatalogLoader(async () => {
          attempts += 1;
          if (shouldFail) {
            throw new Error('Сетевой сбой загрузки чанка каталога');
          }
          return [
            {
              id: 'retry_ok_1',
              name: 'Отжимания',
              nameEn: 'Pushups',
              categoryKey: 'chest' as const,
              categoryNameRu: 'Грудь',
              subCategory: 'База',
              primaryMuscle: 'chest' as const,
              secondaryMuscles: [],
              isBodyweight: true,
              requiredEquipment: 'bodyweight' as const,
              equipmentNameRu: 'Свой вес',
              location: 'both' as const,
              difficulty: 'Начинающий' as const,
              type: 'С собственным весом' as const,
              homeFriendly: true,
              defaultSets: 3,
              defaultReps: 12,
              defaultWeight: 0,
              defaultRestSeconds: 60,
              technique: 'Ровный корпус',
              alternatives: [],
            },
          ];
        });

        let caughtMsg = '';
        try {
          await loader.load();
        } catch (err: any) {
          caughtMsg = err?.message || '';
        }
        if (!caughtMsg.includes('Сетевой сбой') || loader.isLoaded()) {
          throw new Error('Ошибка импорта должна пробрасываться без кэширования невалидного состояния');
        }

        shouldFail = false;
        const recovered = await loader.load();
        if (attempts !== 2 || !loader.isLoaded() || recovered.length !== 1) {
          throw new Error('Повторный вызов load() после ошибки обязан успешно загрузить каталог');
        }

        // Проверяем UI-сценарий ошибки и восстановления по кнопке «Повторить»
        resetFullExerciseCatalogCacheForTests();
        const origLoadAll = StorageService.loadAllExercises.bind(StorageService);
        let uiFail = true;
        (StorageService as any).loadAllExercises = async () => {
          if (uiFail) {
            throw new Error('Ошибка загрузки чанка каталога');
          }
          return origLoadAll();
        };

        const envInit = setupReactDomTestEnv();
        let ExerciseLibraryView: any;
        let createRootFn: any;
        let flushSyncFn: any;
        try {
          const [{ createRoot, flushSync }, mod] = await Promise.all([
            getReactDomHelpers(),
            import('../../components/ExerciseLibraryView'),
          ]);
          createRootFn = createRoot;
          flushSyncFn = flushSync;
          ExerciseLibraryView = mod.ExerciseLibraryView;
        } finally {
          await new Promise((r) => setTimeout(r, 15));
          envInit.cleanup();
        }

        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');

          flushSyncFn(() => {
            root.render(React.createElement(ExerciseLibraryView, {}));
          });
          await new Promise((r) => setTimeout(r, 25));

          const alertEl = container.querySelector('[role="alert"]');
          if (!alertEl || !(alertEl.textContent || '').includes('Ошибка загрузки чанка каталога')) {
            throw new Error('При ошибке импорта в UI должен отображаться role="alert" с текстом ошибки');
          }

          const retryBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').trim() === 'Повторить'
          );
          if (!retryBtn) {
            throw new Error('При ошибке импорта в UI должна отображаться кнопка «Повторить»');
          }

          uiFail = false;
          flushSyncFn(() => retryBtn.click());
          await new Promise((r) => setTimeout(r, 40));

          if (container.querySelector('[role="alert"]')) {
            throw new Error('После успешной повторной загрузки alert ошибки должен исчезнуть');
          }
          if (!(container.textContent || '').includes('Жим штанги')) {
            throw new Error('После восстановления каталог упражнений должен отобразиться в UI');
          }

          return 'Ошибка импорта перехвачена в лоадере и UI, повторная загрузка успешно восстановила каталог';
        } finally {
          (StorageService as any).loadAllExercises = origLoadAll;
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );
  } finally {
    await loadFullExerciseCatalog().catch(() => undefined);
    console.error = originalConsoleError;
  }

  return results;
}

export async function runCalendarRealDataTests(): Promise<TestCaseResult[]> {
  const results: TestCaseResult[] = [];
  const group = 'Календарь и реальные тренировки';

  const runScenario = async (name: string, fn: () => Promise<string>) => {
    try {
      const details = await fn();
      results.push({ group, name, passed: true, details });
    } catch (err: any) {
      results.push({ group, name, passed: false, details: err?.message || String(err) });
    }
  };

  const originalConsoleError = console.error;
  console.error = (...args: any[]) => {
    const first = String(args[0] || '');
    if (first.includes('Warning:') || first.includes('[FORM Storage]')) return;
    originalConsoleError(...args);
  };

  let prevSkipAnimations: boolean | undefined;
  try {
    const { MotionGlobalConfig } = await import('motion/react');
    prevSkipAnimations = MotionGlobalConfig.skipAnimations;
    MotionGlobalConfig.skipAnimations = true;

    const envInit = setupReactDomTestEnv();
    let AnnualHeatmapCalendar: any;
    let MonthCalendar: any;
    let DayDetailsModal: any;
    let OverviewTab: any;
    let BottomNavigation: any;
    let createRootFn: any;
    let flushSyncFn: any;
    try {
      const [{ createRoot, flushSync }, annualMod, monthMod, dayModalMod, overviewMod, navMod] = await Promise.all([
        getReactDomHelpers(),
        import('../../components/AnnualHeatmapCalendar'),
        import('../../components/MonthCalendar'),
        import('../../components/DayDetailsModal'),
        import('../../components/OverviewTab'),
        import('../../components/BottomNavigation'),
      ]);
      createRootFn = createRoot;
      flushSyncFn = flushSync;
      AnnualHeatmapCalendar = annualMod.AnnualHeatmapCalendar;
      MonthCalendar = monthMod.MonthCalendar;
      DayDetailsModal = dayModalMod.DayDetailsModal;
      OverviewTab = overviewMod.OverviewTab;
      BottomNavigation = navMod.BottomNavigation;
    } finally {
      await new Promise((r) => setTimeout(r, 15));
      envInit.cleanup();
    }

    const currentYear = new Date().getFullYear();
    const { buildAnnualCalendarData } = await import('../calendar');

    // 1. Первый запуск и полностью пустой календарь (0 тренировок)
    await runScenario(
      'Первый запуск и пустой календарь: 0 тренировок, 0 зелёных и 0 красных ячеек (без фиктивных 158)',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          StorageService.checkAndPurgeLegacyData();
          const sessions = StorageService.getWorkoutSessions();
          const activityMap = StorageService.getActivityMap(currentYear);
          const yearStats = StorageService.getYearStats(currentYear);

          if (sessions.length !== 0) {
            throw new Error(`На первом запуске form_workout_sessions должен быть пуст, получено ${sessions.length}`);
          }
          if (Object.keys(activityMap).length !== 0) {
            throw new Error(`getActivityMap должен быть пуст, получено ${JSON.stringify(activityMap)}`);
          }
          if (yearStats.completed !== 0 || yearStats.skipped !== 0 || yearStats.streakDays !== 0) {
            throw new Error(`getYearStats должен возвращать нули: ${JSON.stringify(yearStats)}`);
          }

          flushSyncFn(() => {
            root.render(
              React.createElement(
                'div',
                {},
                React.createElement(AnnualHeatmapCalendar, {
                  year: currentYear,
                  sessions,
                  activityMap,
                }),
                React.createElement(MonthCalendar, {
                  activityMap,
                  onDayClick: () => undefined,
                })
              )
            );
          });

          const countEl = container.querySelector('[data-testid="calendar-completed-count"]');
          if (!countEl || (countEl.textContent || '').trim() !== '0') {
            throw new Error(`Ожидался счётчик 0, получено "${countEl?.textContent}"`);
          }
          const fullText = container.textContent || '';
          if (fullText.includes('158')) {
            throw new Error('В пустом календаре обнаружен фиктивный счётчик 158');
          }
          const completedCells = container.querySelectorAll('[data-status="completed"]').length;
          const skippedCells = container.querySelectorAll('[data-status="skipped"]').length;
          if (completedCells !== 0 || skippedCells !== 0) {
            throw new Error(
              `Пустой календарь не должен содержать цветных ячеек (completed=${completedCells}, skipped=${skippedCells})`
            );
          }

          return 'При пустой истории календарь и счётчик полностью пустые (0 / 0 / 0)';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 2. Одна завершённая тренировка из form_workout_sessions + иммунитет к фейковым записям и незавершённым сессиям
    await runScenario(
      'Одна завершённая тренировка из form_workout_sessions (игнорирует старые фейки в form_activity_days и черновики)',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          ctx.store.set(
            'form_activity_days',
            JSON.stringify({
              [`${currentYear}-01-02`]: 'completed',
              [`${currentYear}-01-03`]: 'skipped',
              [`${currentYear}-01-04`]: 'completed',
            })
          );

          StorageService.saveWorkoutSession({
            id: 'w_in_prog',
            name: 'Незавершённая',
            date: `${currentYear}-01-05`,
            startTime: '10:00',
            durationMinutes: 15,
            totalVolumeKg: 0,
            completedSets: 0,
            status: 'in_progress',
            exercises: [],
          });

          if (Object.keys(StorageService.getActivityMap(currentYear)).length !== 0) {
            throw new Error('Старые фейковые отметки в form_activity_days и in_progress не должны попадать в getActivityMap');
          }

          const targetDate = `${currentYear}-01-10`;
          StorageService.saveWorkoutSession({
            id: 'w_real_1',
            name: 'Реальная тренировка 1',
            date: targetDate,
            startTime: '18:30',
            durationMinutes: 45,
            totalVolumeKg: 2400,
            completedSets: 8,
            status: 'completed',
            exercises: [],
          });

          const sessions = StorageService.getWorkoutSessions();
          const activityMap = StorageService.getActivityMap(currentYear);

          flushSyncFn(() => {
            root.render(
              React.createElement(AnnualHeatmapCalendar, {
                year: currentYear,
                sessions,
                activityMap,
              })
            );
          });

          const countEl = container.querySelector('[data-testid="calendar-completed-count"]');
          if (!countEl || (countEl.textContent || '').trim() !== '1') {
            throw new Error(`Ожидался счётчик 1, получено "${countEl?.textContent}"`);
          }
          if (!(container.textContent || '').includes('тренировка')) {
            throw new Error('Ожидалась корректная подпись "1 тренировка"');
          }

          const completedCells = container.querySelectorAll('[data-status="completed"]');
          const skippedCells = container.querySelectorAll('[data-status="skipped"]');
          if (completedCells.length !== 1 || completedCells[0].getAttribute('data-date') !== targetDate) {
            throw new Error(`Ожидалась ровно 1 зелёная ячейка на ${targetDate}`);
          }
          if (skippedCells.length !== 0) {
            throw new Error(`Ожидалось 0 красных ячеек, получено ${skippedCells.length}`);
          }

          return `1 реальная тренировка на ${targetDate} отображается 1 зелёной ячейкой без фейковых данных`;
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 3. Несколько тренировок в разные дни, подтверждённый пропуск плана и сохранение после перезапуска
    await runScenario(
      'Несколько тренировок, подтверждённый пропуск запланированного дня и сохранение после перезапуска',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        let root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');

          const day1 = `${currentYear}-01-12`;
          const day2 = `${currentYear}-01-14`;
          const skipDate = `${currentYear}-01-15`;
          const [sy, sm, sd] = skipDate.split('-').map(Number);
          const skipDow = (new Date(sy, sm - 1, sd).getDay() + 6) % 7;

          const schedule = [0, 1, 2, 3, 4, 5, 6].map((dow) => ({
            dayOfWeek: dow,
            dayName: ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'][dow],
            fullDayName: ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'][dow],
            activities:
              dow === skipDow
                ? [
                    {
                      id: 'plan_1',
                      sportType: 'strength' as const,
                      title: 'План дня',
                      startTime: '19:00',
                      durationMinutes: 60,
                      intensity: 'medium' as const,
                    },
                  ]
                : [],
          }));
          StorageService.saveWeeklySchedule(schedule);
          StorageService.setDayStatus(skipDate, 'skipped');

          StorageService.saveWorkoutSession({
            id: 'w_multi_1',
            name: 'Грудь',
            date: day1,
            startTime: '10:00',
            durationMinutes: 40,
            totalVolumeKg: 2000,
            completedSets: 6,
            status: 'completed',
            exercises: [],
          });
          StorageService.saveWorkoutSession({
            id: 'w_multi_2',
            name: 'Спина',
            date: day2,
            startTime: '11:00',
            durationMinutes: 50,
            totalVolumeKg: 3000,
            completedSets: 9,
            status: 'completed',
            exercises: [],
          });
          StorageService.saveWorkoutSession({
            id: 'w_multi_3',
            name: 'Кардио+Пресс',
            date: day2,
            startTime: '18:00',
            durationMinutes: 25,
            totalVolumeKg: 500,
            completedSets: 4,
            status: 'completed',
            exercises: [],
          });

          const calCheck = buildAnnualCalendarData({
            year: currentYear,
            workoutSessions: StorageService.getWorkoutSessions(),
            weeklySchedule: schedule,
            rawActivityMap: { [skipDate]: 'skipped' },
            now: new Date(currentYear, 11, 20, 12, 0, 0),
          });
          if (
            calCheck.completedWorkoutsCount !== 3 ||
            calCheck.completedDaysCount !== 2 ||
            calCheck.missedCount !== 1
          ) {
            throw new Error(
              `Ожидалось 3 тренировки / 2 дня / 1 пропуск, получено ${calCheck.completedWorkoutsCount}/${calCheck.completedDaysCount}/${calCheck.missedCount}`
            );
          }

          flushSyncFn(() => {
            root.render(
              React.createElement(AnnualHeatmapCalendar, {
                year: currentYear,
                sessions: StorageService.getWorkoutSessions(),
                weeklySchedule: StorageService.getWeeklySchedule(),
                activityMap: StorageService.getActivityMap(currentYear),
              })
            );
          });

          // Имитируем перезапуск приложения (unmount + сброс флагов сессии + повторное чтение из localStorage)
          flushSyncFn(() => root.unmount());
          resetMigrationSessionFlagForTests();
          StorageService.checkAndPurgeLegacyData();

          const reloadedSessions = StorageService.getWorkoutSessions();
          const reloadedMap = StorageService.getActivityMap(currentYear);
          const reloadedSchedule = StorageService.getWeeklySchedule();

          root = createRootFn(container);
          flushSyncFn(() => {
            root.render(
              React.createElement(AnnualHeatmapCalendar, {
                year: currentYear,
                sessions: reloadedSessions,
                weeklySchedule: reloadedSchedule,
                activityMap: reloadedMap,
              })
            );
          });

          const countEl = container.querySelector('[data-testid="calendar-completed-count"]');
          if (!countEl || (countEl.textContent || '').trim() !== '3') {
            throw new Error(`После перезапуска ожидалось 3 тренировки, получено "${countEl?.textContent}"`);
          }
          const completedDates = Array.from(container.querySelectorAll('[data-status="completed"]')).map((el) =>
            el.getAttribute('data-date')
          );
          const skippedDates = Array.from(container.querySelectorAll('[data-status="skipped"]')).map((el) =>
            el.getAttribute('data-date')
          );

          if (completedDates.length !== 2 || !completedDates.includes(day1) || !completedDates.includes(day2)) {
            throw new Error(`После перезапуска неверные зелёные дни: ${JSON.stringify(completedDates)}`);
          }
          if (skippedDates.length !== 1 || skippedDates[0] !== skipDate) {
            throw new Error(`После перезапуска красная ячейка должна быть только на ${skipDate}, получено ${JSON.stringify(skippedDates)}`);
          }

          return 'Несколько тренировок (3 сессии / 2 дня) и 1 подтверждённый пропуск точно сохраняются после перезапуска без фейковых данных';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 4. Безопасная миграция очищает устаревшие фиктивные записи form_activity_days без потери реальных тренировок и расписания
    await runScenario(
      'Безопасная миграция очищает устаревшие фиктивные записи form_activity_days, сохраняя реальные тренировки и расписание',
      async () => {
        const ctx = setupReactDomTestEnv();

        try {
          const realDate = `${currentYear}-02-10`;
          const validSkipDate = `${currentYear}-02-12`;
          const [vy, vm, vd] = validSkipDate.split('-').map(Number);
          const validSkipDow = (new Date(vy, vm - 1, vd).getDay() + 6) % 7;

          const schedule = [0, 1, 2, 3, 4, 5, 6].map((dow) => ({
            dayOfWeek: dow,
            dayName: ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'][dow],
            fullDayName: ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'][dow],
            activities:
              dow === validSkipDow
                ? [
                    {
                      id: 'plan_mig_1',
                      sportType: 'strength' as const,
                      title: 'План Чт',
                      startTime: '19:00',
                      durationMinutes: 60,
                      intensity: 'medium' as const,
                    },
                  ]
                : [],
          }));
          const scheduleJson = JSON.stringify(schedule);
          const workoutsJson = JSON.stringify([
            {
              id: 'w_mig_keep',
              name: 'Реальная силовая',
              date: realDate,
              startTime: '18:00',
              durationMinutes: 45,
              totalVolumeKg: 2500,
              completedSets: 9,
              status: 'completed',
              exercises: [],
            },
          ]);

          ctx.store.set('form_schema_version_v1', '11');
          ctx.store.set('form_weekly_schedule_v1', scheduleJson);
          ctx.store.set('form_workout_sessions', workoutsJson);
          ctx.store.set(
            'form_activity_days',
            JSON.stringify({
              [`${currentYear}-01-01`]: 'completed', // фиктивная старая отметка
              [`${currentYear}-01-02`]: 'skipped', // фиктивный пропуск без расписания
              [realDate]: 'completed', // реальная тренировка
              [validSkipDate]: 'skipped', // подтверждённый пропуск по расписанию
            })
          );

          StorageService.checkAndPurgeLegacyData();

          const cleanedRaw = ctx.store.get('form_activity_days');
          if (!cleanedRaw) {
            throw new Error('Ключ form_activity_days не должен быть удалён полностью');
          }
          const cleaned = JSON.parse(cleanedRaw);
          if (
            `${currentYear}-01-01` in cleaned ||
            `${currentYear}-01-02` in cleaned ||
            cleaned[realDate] !== 'completed' ||
            cleaned[validSkipDate] !== 'skipped'
          ) {
            throw new Error(`Неожиданный результат очистки form_activity_days: ${cleanedRaw}`);
          }
          if (ctx.store.get('form_workout_sessions') !== workoutsJson) {
            throw new Error('Миграция очистки не должна изменять или затирать form_workout_sessions');
          }
          if (ctx.store.get('form_weekly_schedule_v1') !== scheduleJson) {
            throw new Error('Миграция очистки не должна изменять или затирать form_weekly_schedule_v1');
          }

          // Повторный вызов после перезапуска идемпотентен
          resetMigrationSessionFlagForTests();
          StorageService.checkAndPurgeLegacyData();
          if (ctx.store.get('form_activity_days') !== cleanedRaw) {
            throw new Error('Повторная миграция очистки должна быть идемпотентной');
          }

          return 'Устаревшие фиктивные записи очищены в form_activity_days; реальные тренировки и расписание полностью сохранены';
        } finally {
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 5. DayDetailsModal поясняет, почему нельзя отметить пропуск без расписания недели
    await runScenario(
      'DayDetailsModal показывает пояснение о пропуске только при отсутствии тренировки в расписании недели',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        let root = createRootFn(container);

        try {
          const targetDate = `${currentYear}-03-16`;
          const [ty, tm, td] = targetDate.split('-').map(Number);
          const targetDow = (new Date(ty, tm - 1, td).getDay() + 6) % 7;

          const emptySchedule = [0, 1, 2, 3, 4, 5, 6].map((dow) => ({
            dayOfWeek: dow,
            dayName: ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'][dow],
            fullDayName: ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'][dow],
            activities: [],
          }));

          // Без расписания: кнопки «Пропуск» нет, отображается пояснение
          flushSyncFn(() => {
            root.render(
              React.createElement(DayDetailsModal, {
                dateStr: targetDate,
                currentStatus: 'none',
                strengthSessions: [],
                sportSessions: [],
                weeklySchedule: emptySchedule,
                onSetStatus: () => undefined,
                onStartWorkoutForDay: () => undefined,
                onAddSportSession: () => undefined,
                onClose: () => undefined,
              })
            );
          });

          const portalRoot = ctx.dom.window.document.body;
          const dialogWithoutPlan = portalRoot.querySelector('[role="dialog"]');
          if (!dialogWithoutPlan) {
            throw new Error('Модальное окно DayDetailsModal не отрендерилось в DOM');
          }

          const textWithoutPlan = dialogWithoutPlan.textContent || '';
          if (!textWithoutPlan.includes('Пропуск можно отметить только для дней из расписания недели.')) {
            throw new Error('Без расписания в DayDetailsModal должно отображаться пояснение о невозможности отметить пропуск');
          }
          const skipBtnWithoutPlan = Array.from(dialogWithoutPlan.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Пропуск'
          );
          if (skipBtnWithoutPlan) {
            throw new Error('Без расписания кнопка «Пропуск» не должна отображаться');
          }

          // С расписанием: кнопка «Пропуск» появляется, пояснение скрывается
          const plannedSchedule = emptySchedule.map((d) =>
            d.dayOfWeek === targetDow
              ? {
                  ...d,
                  activities: [
                    {
                      id: 'p_day',
                      sportType: 'strength' as const,
                      title: 'Силовая по плану',
                      startTime: '19:00',
                      durationMinutes: 50,
                      intensity: 'medium' as const,
                    },
                  ],
                }
              : d
          );

          flushSyncFn(() => {
            root.render(
              React.createElement(DayDetailsModal, {
                dateStr: targetDate,
                currentStatus: 'none',
                strengthSessions: [],
                sportSessions: [],
                weeklySchedule: plannedSchedule,
                onSetStatus: () => undefined,
                onStartWorkoutForDay: () => undefined,
                onAddSportSession: () => undefined,
                onClose: () => undefined,
              })
            );
          });

          const dialogWithPlan = portalRoot.querySelector('[role="dialog"]');
          if (!dialogWithPlan) {
            throw new Error('Модальное окно DayDetailsModal с расписанием не отрендерилось в DOM');
          }
          const textWithPlan = dialogWithPlan.textContent || '';
          const skipBtnWithPlan = Array.from(dialogWithPlan.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Пропуск'
          );
          if (!skipBtnWithPlan) {
            throw new Error('При наличии запланированной тренировки кнопка «Пропуск» должна отображаться');
          }
          if (textWithPlan.includes('Пропуск можно отметить только для дней из расписания недели.')) {
            throw new Error('При наличии расписания пояснение об отсутствии расписания не должно отображаться');
          }

          return 'DayDetailsModal корректно скрывает/показывает кнопку «Пропуск» и пояснение в зависимости от расписания недели';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    // 6. Переработанный главный экран OverviewTab: только нужные блоки, календарь сохранён, карточки #11181B без градиентов
    await runScenario(
      'OverviewTab: дата, краткая статистика, календарь, план на сегодня, быстрый старт, единый графитовый фон и навигация',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          const today = `${currentYear}-02-10`;
          StorageService.saveWorkoutSession({
            id: 'w_overview_1',
            name: 'День А',
            date: today,
            startTime: '18:00',
            durationMinutes: 45,
            totalVolumeKg: 1200,
            completedSets: 4,
            status: 'completed',
            exercises: [
              {
                id: 'ex1',
                exerciseId: 'barbell_bench_press_flat',
                name: 'Жим штанги лёжа',
                targetMuscle: 'chest',
                isBodyweight: false,
                restSeconds: 90,
                sets: [{ setNumber: 1, weightKg: 60, reps: 10, completed: true }],
              },
            ],
          });

          const sessions = StorageService.getWorkoutSessions();
          const activityMap = StorageService.getActivityMap(currentYear);
          const stats = StorageService.getYearStats(currentYear);
          const totalActivityStats = StorageService.getTotalActivityStats(currentYear);

          let quickStartClicks = 0;
          let scheduleClicks = 0;
          let navChanges: string[] = [];

          flushSyncFn(() => {
            root.render(
              React.createElement(
                React.Fragment,
                null,
                React.createElement(OverviewTab, {
                  year: currentYear,
                  onYearChange: () => undefined,
                  activityMap,
                  sessions,
                  stats,
                  totalActivityStats,
                  weeklySchedule: [],
                  onDayClick: () => undefined,
                  programs: [],
                  onStartWorkout: () => undefined,
                  onOpenWeeklySchedule: () => {
                    scheduleClicks++;
                  },
                  onOpenSportModal: () => undefined,
                  onCreateProgram: () => undefined,
                  onQuickStart: () => {
                    quickStartClicks++;
                  },
                }),
                React.createElement(BottomNavigation, {
                  activeTab: 'overview',
                  onChangeTab: (tab: string) => navChanges.push(tab),
                })
              )
            );
          });

          const html = container.innerHTML;
          if (html.includes('bg-gradient-') || html.includes('radial-gradient')) {
            throw new Error('На карточках главного экрана не должно быть градиентов');
          }
          if (html.includes('Физическая активность') || html.includes('Дневник активности')) {
            throw new Error('Лишние декоративные плашки не должны присутствовать на главном экране');
          }

          const cards = Array.from(container.querySelectorAll('section, [data-testid="calendar-completed-count"]'));
          if (cards.length < 4) {
            throw new Error('На главном экране должны отображаться статистика, календарь, план на сегодня и быстрый старт');
          }

          const overviewCards = Array.from(container.querySelectorAll('section'));
          for (const card of overviewCards) {
            if (!card.className.includes('bg-[#11181B]') || !card.className.includes('border-[#1E282B]')) {
              throw new Error(`Карточка главного экрана должна иметь единый графитовый цвет как календарь: ${card.className}`);
            }
          }

          const calendarCount = container.querySelector('[data-testid="calendar-completed-count"]');
          if (!calendarCount || (calendarCount.textContent || '').trim() !== '1') {
            throw new Error(`Календарь должен показывать реальное количество тренировок (1), получено: ${calendarCount?.textContent}`);
          }

          const totalSessionsEl = container.querySelector('[data-testid="overview-total-sessions"]');
          if (!totalSessionsEl || (totalSessionsEl.textContent || '').trim() !== '1') {
            throw new Error(`Краткая статистика должна показывать реальное число тренировок (1), получено: ${totalSessionsEl?.textContent}`);
          }

          const quickStartBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').trim() === 'Быстрый старт'
          );
          if (!quickStartBtn) {
            throw new Error('Кнопка «Быстрый старт» не найдена на главном экране');
          }
          flushSyncFn(() => quickStartBtn.click());
          if (quickStartClicks !== 1) {
            throw new Error('Клик по «Быстрый старт» должен вызывать onQuickStart');
          }

          const scheduleBtn = Array.from(container.querySelectorAll('button')).find((b) =>
            (b.textContent || '').includes('Расписание')
          );
          if (!scheduleBtn) {
            throw new Error('Кнопка «Расписание» в блоке «План на сегодня» не найдена');
          }
          flushSyncFn(() => scheduleBtn.click());
          if (scheduleClicks !== 1) {
            throw new Error('Клик по «Расписание» должен вызывать onOpenWeeklySchedule');
          }

          const workoutsNavBtn = container.querySelector('nav button[aria-label="Тренировки"]') as HTMLButtonElement | null;
          if (!workoutsNavBtn) {
            throw new Error('Нижняя навигация (вкладка «Тренировки») должна отображаться');
          }
          flushSyncFn(() => workoutsNavBtn.click());
          if (navChanges[0] !== 'workouts') {
            throw new Error('Клик по нижней навигации должен переключать вкладку');
          }

          return 'Главный экран содержит все 5 обязательных блоков в едином графитовом стиле без градиентов с живыми данными и навигацией';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );
  } finally {
    if (prevSkipAnimations !== undefined) {
      const { MotionGlobalConfig } = await import('motion/react');
      MotionGlobalConfig.skipAnimations = prevSkipAnimations;
    }
    console.error = originalConsoleError;
  }

  return results;
}

export async function runPersonalRecordsUiTests(): Promise<TestCaseResult[]> {
  const group = 'Personal Records UI';
  const results: TestCaseResult[] = [];
  const originalConsoleError = console.error;
  let prevSkipMotion: boolean | undefined;
  let prevSkipFramer: boolean | undefined;

  try {
    console.error = () => {};
    const envInit = setupReactDomTestEnv();
    let createRootFn: any;
    let flushSyncFn: any;
    let ExerciseProgressModal: any;
    let WorkoutsTab: any;
    let ProfileTab: any;

    try {
      const [{ createRoot, flushSync }, mReact, fMotion, progMod, workoutsMod, profileMod] = await Promise.all([
        getReactDomHelpers(),
        import('motion/react'),
        import('framer-motion'),
        import('../../components/ExerciseProgressModal'),
        import('../../components/WorkoutsTab'),
        import('../../components/ProfileTab'),
      ]);
      createRootFn = createRoot;
      flushSyncFn = flushSync;
      prevSkipMotion = mReact.MotionGlobalConfig.skipAnimations;
      prevSkipFramer = fMotion.MotionGlobalConfig.skipAnimations;
      mReact.MotionGlobalConfig.skipAnimations = true;
      fMotion.MotionGlobalConfig.skipAnimations = true;
      ExerciseProgressModal = progMod.ExerciseProgressModal;
      WorkoutsTab = workoutsMod.WorkoutsTab;
      ProfileTab = profileMod.ProfileTab;
    } finally {
      envInit.cleanup();
    }

    const runScenario = async (name: string, fn: () => Promise<string>) => {
      try {
        const details = await fn();
        results.push({ group, name, passed: true, details });
      } catch (err: any) {
        results.push({
          group,
          name,
          passed: false,
          details: err?.message || String(err),
        });
      }
    };

    const noop = () => undefined;

    await runScenario(
      'ExerciseProgressModal скрывает «Макс. вес» для strictly bodyweight-only и не показывает «0 кг» для комбинированных без доп. отягощения',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.saveWorkoutSession({
            id: 'ui_pr_s1',
            name: 'База',
            date: '2026-11-10',
            startTime: '12:00',
            durationMinutes: 40,
            totalVolumeKg: 500,
            completedSets: 2,
            status: 'completed',
            exercises: [
              {
                id: 'u_push',
                exerciseId: 'pushups_classic',
                name: 'Отжимания классические',
                targetMuscle: 'chest_mid',
                isBodyweight: true,
                requiredEquipment: 'bodyweight',
                restSeconds: 60,
                sets: [{ setNumber: 1, weightKg: 0, reps: 22, completed: true }],
              },
              {
                id: 'u_pull',
                exerciseId: 'pullups_classic',
                name: 'Подтягивания широким хватом',
                targetMuscle: 'lats',
                isBodyweight: true,
                requiredEquipment: 'pullup_bar',
                restSeconds: 90,
                sets: [{ setNumber: 1, weightKg: 0, reps: 14, completed: true }],
              },
            ],
          });

          // 1. Strictly bodyweight-only
          flushSyncFn(() => {
            root.render(
              React.createElement(ExerciseProgressModal, {
                key: 'pushups_classic',
                exercise: {
                  id: 'pushups_classic',
                  name: 'Отжимания классические',
                  primaryMuscle: 'chest_mid',
                  isBodyweight: true,
                  requiredEquipment: 'bodyweight',
                },
                onClose: noop,
              })
            );
          });

          const portalBody = ctx.dom.window.document.body;
          const bwText = portalBody.textContent || '';
          if (!bwText.includes('Отжимания классические')) {
            throw new Error(`ExerciseProgressModal не отрендерился для pushups_classic: ${bwText}`);
          }
          if (bwText.includes('Макс. вес')) {
            throw new Error('Вкладка «Макс. вес» не должна отображаться для strictly bodyweight-only');
          }
          if (!bwText.includes('Рекорд (PR)22повт') && (!bwText.includes('22') || !bwText.includes('повт'))) {
            throw new Error(`Ожидался рекорд 22 повт для отжиманий, получено: ${bwText}`);
          }
          if (bwText.includes('Рекорд (PR)0кг')) {
            throw new Error(`На экране strictly bodyweight-only Рекорд (PR) не должен быть 0 кг: ${bwText}`);
          }

          // 2. Combined unweighted (0 kg)
          flushSyncFn(() => {
            root.render(
              React.createElement(ExerciseProgressModal, {
                key: 'pullups_classic',
                exercise: {
                  id: 'pullups_classic',
                  name: 'Подтягивания широким хватом',
                  primaryMuscle: 'lats',
                  isBodyweight: true,
                  requiredEquipment: 'pullup_bar',
                },
                onClose: noop,
              })
            );
          });

          const combText = portalBody.textContent || '';
          if (!combText.includes('Подтягивания широким хватом')) {
            throw new Error(`ExerciseProgressModal не отрендерился для подтягиваний: ${combText}`);
          }
          if (!combText.includes('14') || !combText.includes('повт')) {
            throw new Error(`По умолчанию для подтягиваний без веса должен открываться график повторений (14 повт), получено: ${combText}`);
          }

          const maxWeightTab = Array.from(portalBody.querySelectorAll('button')).find((b) =>
            (b.textContent || '').includes('Макс. вес')
          );
          if (!maxWeightTab) {
            throw new Error('Для комбинированного упражнения вкладка «Макс. вес» должна оставаться доступной');
          }
          flushSyncFn(() => maxWeightTab.click());
          const combWeightText = portalBody.textContent || '';
          if (!combWeightText.includes('Рекорд (PR)—') || combWeightText.includes('Рекорд (PR)0кг')) {
            throw new Error(`Во вкладке «Макс. вес» без доп. веса Рекорд (PR) должен показывать «—», а не «0 кг»: ${combWeightText}`);
          }

          return 'ExerciseProgressModal корректно скрывает «Макс. вес» для bodyweight-only и не выводит «0 кг» для комбинированных';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );

    await runScenario(
      'WorkoutsTab и ProfileTab корректно отображают PR для турника по повторениям при 0 кг и +вес кг при доп. отягощении',
      async () => {
        const ctx = setupReactDomTestEnv();
        const container = ctx.dom.window.document.getElementById('root')!;
        const root = createRootFn(container);

        try {
          ctx.store.set('form_schema_version_v1', '11');
          StorageService.updateProfile({ name: 'Тест', weightKg: 78 });
          StorageService.saveWorkoutSession({
            id: 'ui_tab_s1',
            name: 'Турник без веса',
            date: '2026-11-11',
            startTime: '18:00',
            durationMinutes: 40,
            totalVolumeKg: 600,
            completedSets: 2,
            status: 'completed',
            exercises: [
              {
                id: 'tp_pull_1',
                exerciseId: 'pullups_classic',
                name: 'Подтягивания широким хватом',
                targetMuscle: 'lats',
                isBodyweight: true,
                requiredEquipment: 'pullup_bar',
                restSeconds: 90,
                sets: [{ setNumber: 1, weightKg: 0, reps: 16, completed: true }],
              },
              {
                id: 'tp_bench_zero',
                exerciseId: 'barbell_bench_press_flat',
                name: 'Жим штанги лежа',
                targetMuscle: 'chest_mid',
                isBodyweight: false,
                requiredEquipment: 'barbell',
                restSeconds: 90,
                sets: [{ setNumber: 1, weightKg: 0, reps: 10, completed: true }],
              },
            ],
          });

          const sessions1 = StorageService.getWorkoutSessions();
          const profile = StorageService.getProfile();
          const emptyStats = StorageService.getMuscleStats();

          // Проверяем WorkoutsTab -> История
          flushSyncFn(() => {
            root.render(
              React.createElement(WorkoutsTab, {
                programs: [],
                sessions: sessions1,
                weeklySchedule: [],
                requestedSubTab: { tab: 'history' },
                onStartProgramWorkout: noop,
                onStartCustomQuickWorkout: noop,
                onCreateProgram: noop,
                onGenerateProgram: noop,
                onEditProgram: noop,
                onDuplicateProgram: noop,
                onDeleteProgram: noop,
                onDeleteSession: noop,
              })
            );
          });

          const wtText1 = container.textContent || '';
          if (!wtText1.includes('16 повт')) {
            throw new Error(`WorkoutsTab должен показывать «16 повт» для подтягиваний без веса: ${wtText1}`);
          }
          if (wtText1.includes('0 кг')) {
            throw new Error(`WorkoutsTab не должен выводить «0 кг» в личных рекордах: ${wtText1}`);
          }

          // Проверяем ProfileTab -> вкладка «Турник» (без веса)
          flushSyncFn(() => {
            root.render(
              React.createElement(ProfileTab, {
                profile,
                onUpdateProfile: noop,
                muscleStats: emptyStats,
                sessions: sessions1,
                onOpenEquipment: noop,
                onOpenParameters: noop,
                onOpenSettings: noop,
              })
            );
          });

          const pullupsTabBtn = Array.from(container.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Турник'
          );
          if (!pullupsTabBtn) throw new Error('Вкладка «Турник» в ProfileTab не найдена');
          flushSyncFn(() => pullupsTabBtn.click());

          const profText1 = container.textContent || '';
          if (!profText1.includes('16 повт (макс)')) {
            throw new Error(`ProfileTab при 0 кг должен показывать «16 повт (макс)», получено: ${profText1}`);
          }

          // Добавляем тренировку с доп. весом +15 кг × 8
          StorageService.saveWorkoutSession({
            id: 'ui_tab_s2',
            name: 'Турник с блином',
            date: '2026-11-14',
            startTime: '18:00',
            durationMinutes: 45,
            totalVolumeKg: 900,
            completedSets: 1,
            status: 'completed',
            exercises: [
              {
                id: 'tp_pull_2',
                exerciseId: 'pullups_classic',
                name: 'Подтягивания широким хватом',
                targetMuscle: 'lats',
                isBodyweight: true,
                requiredEquipment: 'pullup_bar',
                restSeconds: 90,
                sets: [{ setNumber: 1, weightKg: 15, reps: 8, completed: true }],
              },
            ],
          });

          const sessions2 = StorageService.getWorkoutSessions();
          flushSyncFn(() => {
            root.render(
              React.createElement(ProfileTab, {
                profile,
                onUpdateProfile: noop,
                muscleStats: emptyStats,
                sessions: sessions2,
                onOpenEquipment: noop,
                onOpenParameters: noop,
                onOpenSettings: noop,
              })
            );
          });
          const pullupsTabBtn2 = Array.from(container.querySelectorAll('button')).find(
            (b) => (b.textContent || '').trim() === 'Турник'
          );
          flushSyncFn(() => pullupsTabBtn2?.click());

          const profText2 = container.textContent || '';
          if (!profText2.includes('+15 кг (макс)')) {
            throw new Error(`ProfileTab с доп. отягощением должен показывать «+15 кг (макс)», получено: ${profText2}`);
          }

          return 'WorkoutsTab и ProfileTab корректно отображают «16 повт» без веса, «+15 кг» с отягощением и скрывают «0 кг»';
        } finally {
          try {
            flushSyncFn(() => root.unmount());
          } catch {
            // ignore
          }
          await new Promise((r) => setTimeout(r, 15));
          ctx.cleanup();
        }
      }
    );
  } finally {
    if (prevSkipMotion !== undefined) {
      const { MotionGlobalConfig } = await import('motion/react');
      MotionGlobalConfig.skipAnimations = prevSkipMotion;
    }
    if (prevSkipFramer !== undefined) {
      const { MotionGlobalConfig } = await import('framer-motion');
      MotionGlobalConfig.skipAnimations = prevSkipFramer;
    }
    console.error = originalConsoleError;
  }

  return results;
}
