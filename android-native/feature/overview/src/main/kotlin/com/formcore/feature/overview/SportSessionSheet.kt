package com.formcore.feature.overview

import androidx.compose.runtime.Composable
import com.formcore.core.designsystem.SharedSportSessionSheetContent
import com.formcore.core.model.SportSession

@Composable
fun SportSessionSheetContent(
    initialSession: SportSession?,
    defaultDateIso: String,
    externalError: String?,
    onSave: (SportSession) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    SharedSportSessionSheetContent(
        initialSession = initialSession,
        defaultDateIso = defaultDateIso,
        externalError = externalError,
        onSave = onSave,
        onDelete = onDelete,
        onDismiss = onDismiss,
    )
}
