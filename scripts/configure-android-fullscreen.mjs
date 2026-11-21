import fs from 'node:fs';
import path from 'node:path';

const targetRoot = path.resolve(process.argv[2] || 'android');
const appMainDir = path.join(targetRoot, 'app', 'src', 'main');

if (!fs.existsSync(appMainDir)) {
  console.error(`[configure-android-fullscreen] Android main directory not found: ${appMainDir}`);
  process.exit(1);
}

function findMainActivity(dir) {
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      const found = findMainActivity(full);
      if (found) return found;
    } else if (entry.name === 'MainActivity.java' || entry.name === 'MainActivity.kt') {
      return full;
    }
  }
  return null;
}

function writeFileEnsuringDir(filePath, content) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, content, 'utf8');
}

// 1. Ensure dark #080D0E color palette in res/values/colors.xml
const colorsXmlPath = path.join(appMainDir, 'res', 'values', 'colors.xml');
const colorsXml = `<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="form_bg_primary">#080D0E</color>
    <color name="colorPrimary">#080D0E</color>
    <color name="colorPrimaryDark">#080D0E</color>
    <color name="colorAccent">#58C995</color>
</resources>
`;
writeFileEnsuringDir(colorsXmlPath, colorsXml);

// 2. Configure fullscreen dark themes without status bar scrims in res/values/styles.xml
const stylesXmlPath = path.join(appMainDir, 'res', 'values', 'styles.xml');
const stylesXml = `<?xml version="1.0" encoding="utf-8"?>
<resources>

    <style name="AppTheme" parent="Theme.AppCompat.NoActionBar">
        <item name="colorPrimary">@color/colorPrimary</item>
        <item name="colorPrimaryDark">@color/colorPrimaryDark</item>
        <item name="colorAccent">@color/colorAccent</item>
        <item name="windowActionBar">false</item>
        <item name="windowNoTitle">true</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowContentOverlay">@null</item>
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="android:colorBackground">@color/form_bg_primary</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowDrawsSystemBarBackgrounds">true</item>
        <item name="android:fitsSystemWindows">false</item>
    </style>

    <style name="AppTheme.NoActionBar" parent="Theme.AppCompat.NoActionBar">
        <item name="windowActionBar">false</item>
        <item name="windowNoTitle">true</item>
        <item name="android:background">@null</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowContentOverlay">@null</item>
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="android:colorBackground">@color/form_bg_primary</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowDrawsSystemBarBackgrounds">true</item>
        <item name="android:fitsSystemWindows">false</item>
    </style>

    <style name="AppTheme.NoActionBarLaunch" parent="Theme.SplashScreen">
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="windowSplashScreenBackground">@color/form_bg_primary</item>
        <item name="postSplashScreenTheme">@style/AppTheme.NoActionBar</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
    </style>

</resources>
`;
writeFileEnsuringDir(stylesXmlPath, stylesXml);

// 3. API 28+ display cutout mode (prevents black/gray notch bar in fullscreen)
const stylesV28Path = path.join(appMainDir, 'res', 'values-v28', 'styles.xml');
const stylesV28 = `<?xml version="1.0" encoding="utf-8"?>
<resources>

    <style name="AppTheme" parent="Theme.AppCompat.NoActionBar">
        <item name="colorPrimary">@color/colorPrimary</item>
        <item name="colorPrimaryDark">@color/colorPrimaryDark</item>
        <item name="colorAccent">@color/colorAccent</item>
        <item name="windowActionBar">false</item>
        <item name="windowNoTitle">true</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowContentOverlay">@null</item>
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="android:colorBackground">@color/form_bg_primary</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowDrawsSystemBarBackgrounds">true</item>
        <item name="android:fitsSystemWindows">false</item>
        <item name="android:windowLayoutInDisplayCutoutMode">shortEdges</item>
    </style>

    <style name="AppTheme.NoActionBar" parent="Theme.AppCompat.NoActionBar">
        <item name="windowActionBar">false</item>
        <item name="windowNoTitle">true</item>
        <item name="android:background">@null</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowContentOverlay">@null</item>
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="android:colorBackground">@color/form_bg_primary</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowDrawsSystemBarBackgrounds">true</item>
        <item name="android:fitsSystemWindows">false</item>
        <item name="android:windowLayoutInDisplayCutoutMode">shortEdges</item>
    </style>

    <style name="AppTheme.NoActionBarLaunch" parent="Theme.SplashScreen">
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="windowSplashScreenBackground">@color/form_bg_primary</item>
        <item name="postSplashScreenTheme">@style/AppTheme.NoActionBar</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowLayoutInDisplayCutoutMode">shortEdges</item>
    </style>

</resources>
`;
writeFileEnsuringDir(stylesV28Path, stylesV28);

// 4. API 29+ disable system status/nav bar gray contrast scrims
const stylesV29Path = path.join(appMainDir, 'res', 'values-v29', 'styles.xml');
const stylesV29 = `<?xml version="1.0" encoding="utf-8"?>
<resources>

    <style name="AppTheme" parent="Theme.AppCompat.NoActionBar">
        <item name="colorPrimary">@color/colorPrimary</item>
        <item name="colorPrimaryDark">@color/colorPrimaryDark</item>
        <item name="colorAccent">@color/colorAccent</item>
        <item name="windowActionBar">false</item>
        <item name="windowNoTitle">true</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowContentOverlay">@null</item>
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="android:colorBackground">@color/form_bg_primary</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowDrawsSystemBarBackgrounds">true</item>
        <item name="android:fitsSystemWindows">false</item>
        <item name="android:windowLayoutInDisplayCutoutMode">shortEdges</item>
        <item name="android:enforceStatusBarContrast">false</item>
        <item name="android:enforceNavigationBarContrast">false</item>
    </style>

    <style name="AppTheme.NoActionBar" parent="Theme.AppCompat.NoActionBar">
        <item name="windowActionBar">false</item>
        <item name="windowNoTitle">true</item>
        <item name="android:background">@null</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:windowContentOverlay">@null</item>
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="android:colorBackground">@color/form_bg_primary</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowDrawsSystemBarBackgrounds">true</item>
        <item name="android:fitsSystemWindows">false</item>
        <item name="android:windowLayoutInDisplayCutoutMode">shortEdges</item>
        <item name="android:enforceStatusBarContrast">false</item>
        <item name="android:enforceNavigationBarContrast">false</item>
    </style>

    <style name="AppTheme.NoActionBarLaunch" parent="Theme.SplashScreen">
        <item name="android:windowBackground">@color/form_bg_primary</item>
        <item name="windowSplashScreenBackground">@color/form_bg_primary</item>
        <item name="postSplashScreenTheme">@style/AppTheme.NoActionBar</item>
        <item name="android:windowFullscreen">true</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowLayoutInDisplayCutoutMode">shortEdges</item>
        <item name="android:enforceStatusBarContrast">false</item>
        <item name="android:enforceNavigationBarContrast">false</item>
    </style>

</resources>
`;
writeFileEnsuringDir(stylesV29Path, stylesV29);

// 5. API 30+ extend into display cutout in all orientations
const stylesV30Path = path.join(appMainDir, 'res', 'values-v30', 'styles.xml');
const stylesV30 = stylesV29.replace(/shortEdges/g, 'always');
writeFileEnsuringDir(stylesV30Path, stylesV30);

// 6. Match CoordinatorLayout & WebView background and disable fitsSystemWindows in activity_main.xml
const layoutXmlPath = path.join(appMainDir, 'res', 'layout', 'activity_main.xml');
const layoutXml = `<?xml version="1.0" encoding="utf-8"?>
<androidx.coordinatorlayout.widget.CoordinatorLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#080D0E"
    android:fitsSystemWindows="false"
    tools:context=".MainActivity">

    <WebView
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:background="#080D0E"
        android:fitsSystemWindows="false" />
</androidx.coordinatorlayout.widget.CoordinatorLayout>
`;
writeFileEnsuringDir(layoutXmlPath, layoutXml);

// 7. Update MainActivity.java for true Android Immersive / Fullscreen mode
const javaRoot = path.join(appMainDir, 'java');
const mainActivityPath = findMainActivity(javaRoot);
if (!mainActivityPath) {
  console.error(`[configure-android-fullscreen] MainActivity not found under ${javaRoot}`);
  process.exit(1);
}

const existingActivity = fs.readFileSync(mainActivityPath, 'utf8');
const pkgMatch = existingActivity.match(/^\s*package\s+([\w.]+)\s*;?/m);
const packageName = pkgMatch ? pkgMatch[1] : 'com.formcore.app';

const targetJavaPath = path.join(path.dirname(mainActivityPath), 'MainActivity.java');
const mainActivityJava = `package ${packageName};

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private static final int BG_COLOR = Color.parseColor("#080D0E");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyImmersiveFullscreen();
        enforceZeroSystemBarInsets();
    }

    @Override
    public void onResume() {
        super.onResume();
        applyImmersiveFullscreen();
        clearRootMarginsAndPadding();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveFullscreen();
        }
    }

    private void applyImmersiveFullscreen() {
        Window window = getWindow();
        if (window == null) {
            return;
        }

        WindowCompat.setDecorFitsSystemWindows(window, false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS) {
                lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                window.setAttributes(lp);
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                window.setAttributes(lp);
            }
        }

        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        View decorView = window.getDecorView();
        decorView.setBackgroundColor(BG_COLOR);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @SuppressWarnings("deprecation")
            int flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN;
            decorView.setSystemUiVisibility(flags);
        }

        WindowInsetsControllerCompat controller =
            WindowCompat.getInsetsController(window, decorView);
        if (controller != null) {
            controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            );
            controller.hide(WindowInsetsCompat.Type.systemBars());
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }

        if (getBridge() != null && getBridge().getWebView() != null) {
            WebView webView = getBridge().getWebView();
            webView.setBackgroundColor(BG_COLOR);
        }
    }

    private void enforceZeroSystemBarInsets() {
        View content = findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        content.setBackgroundColor(BG_COLOR);

        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            clearViewMarginsAndPadding(v);
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            return new WindowInsetsCompat.Builder(insets)
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.NONE)
                .setInsets(WindowInsetsCompat.Type.ime(), imeInsets)
                .build();
        });
        ViewCompat.requestApplyInsets(content);
    }

    private void clearRootMarginsAndPadding() {
        View content = findViewById(android.R.id.content);
        if (content != null) {
            clearViewMarginsAndPadding(content);
        }
    }

    private void clearViewMarginsAndPadding(View view) {
        if (view.getId() == android.R.id.content
                || view instanceof CoordinatorLayout
                || view instanceof WebView) {
            view.setBackgroundColor(BG_COLOR);
        }
        view.setPadding(0, 0, 0, view.getPaddingBottom());
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                ViewGroup.LayoutParams lp = child.getLayoutParams();
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
                    if (mlp.leftMargin != 0
                            || mlp.topMargin != 0
                            || mlp.rightMargin != 0) {
                        mlp.setMargins(0, 0, 0, mlp.bottomMargin);
                        child.setLayoutParams(mlp);
                    }
                }
                if (child instanceof CoordinatorLayout || child instanceof WebView) {
                    clearViewMarginsAndPadding(child);
                }
            }
        }
    }
}
`;

if (mainActivityPath !== targetJavaPath && fs.existsSync(mainActivityPath)) {
  fs.unlinkSync(mainActivityPath);
}
fs.writeFileSync(targetJavaPath, mainActivityJava, 'utf8');

console.log(`[configure-android-fullscreen] Applied Android immersive fullscreen configuration to ${targetRoot} (package: ${packageName})`);
