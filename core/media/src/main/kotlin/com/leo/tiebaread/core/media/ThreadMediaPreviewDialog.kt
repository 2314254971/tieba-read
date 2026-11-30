package com.leo.tiebaread.core.media

import androidx.compose.runtime.Composable
import com.leo.tiebaread.core.designsystem.ThreadMediaPreviewAction
import com.leo.tiebaread.core.model.ImageContent

@Composable
fun ThreadMediaPreviewDialog(
    action: ThreadMediaPreviewAction,
    onDismiss: () -> Unit,
    onDownloadImage: (ImageContent) -> Unit,
    saveImageAction: ImageSaveAction? = null,
) {
    when (action) {
        is ThreadMediaPreviewAction.Images -> ImageGallery(
            images = action.images,
            initialPage = action.initialPage,
            onDismiss = onDismiss,
            onDownload = onDownloadImage,
            saveAction = saveImageAction,
        )
        is ThreadMediaPreviewAction.Video -> VideoPlayer(
            video = action.video,
            onDismiss = onDismiss,
        )
    }
}
