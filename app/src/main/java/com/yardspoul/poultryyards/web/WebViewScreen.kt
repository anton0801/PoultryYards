package com.yardspoul.poultryyards.web

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowInsetsControllerCompat
import com.yardspoul.poultryyards.attribution.Attribution
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hosts the [AppWebView] for a web install. It opens [url], keeps the stack of windows the page
 * opens, wires up the file chooser (gallery or camera), handles Back, and on first show asks for
 * the notification permission.
 */
@Composable
fun WebViewScreen(url: String) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
        ?: error("WebViewScreen must be hosted in an Activity")
    val host = remember { WebHost() }

    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        host.fileCallback?.onReceiveValue(arrayOf(uri ?: Uri.EMPTY))
        host.fileCallback = null
    }

    val takePhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { taken ->
        val callback = host.fileCallback
        host.fileCallback = null
        val photo = host.photoUri
        callback?.onReceiveValue(if (taken && photo != null) arrayOf(photo) else null)
    }

    val requestNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* nothing to do: the system records the user's choice */ }

    val showFileChooser: (ValueCallback<Array<Uri>>?) -> Unit = { callback ->
        host.fileCallback = callback
        val items = arrayOf("Select from file", "Take a photo")
        AlertDialog.Builder(activity)
            .setTitle("Choose a method")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> pickMedia.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )

                    1 -> try {
                        val photo = createPhotoUri(activity)
                        host.photoUri = photo
                        takePhoto.launch(photo)
                    } catch (e: Exception) {
                        // No camera app, or the launch was denied: release the web input gracefully.
                        host.photoUri = null
                        host.fileCallback?.onReceiveValue(null)
                        host.fileCallback = null
                    }
                }
            }
            .setCancelable(true)
            .setOnCancelListener {
                callback?.onReceiveValue(null)
                host.fileCallback = null
            }
            .show()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
            factory = {
                CookieManager.getInstance().setAcceptCookie(true)
                val container = FrameLayout(it).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
                host.container = container

                val web = AppWebView(
                    host = activity,
                    window = activity.window,
                    onCreateChildWindow = { child ->
                        child.setFileChooserHandler(showFileChooser)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(child, true)
                        host.push(child)
                    },
                ).apply { setFileChooserHandler(showFileChooser) }
                CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

                host.push(web)
                web.load(url)
                container
            },
        )
    }

    // Black status/navigation bars with light icons while the browser is open; restore on exit.
    DisposableEffect(Unit) {
        val window = activity.window
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        val hadLightStatus = controller.isAppearanceLightStatusBars
        val hadLightNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = hadLightStatus
            controller.isAppearanceLightNavigationBars = hadLightNav
        }
    }

    BackHandler {
        val top = host.current
        when {
            top != null && top.canGoBack() -> top.goBack()
            host.stack.size > 1 -> host.pop()
            else -> activity.finish()
        }
    }

    // When the browser opens: ask for the notification permission (Android 13+) and report the
    // install to the push backend so the device enters the push lifecycle.
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        Attribution.reportInstall()
    }
}

/** Owns the on-screen container and the stack of open windows. */
private class WebHost {
    var container: FrameLayout? = null
    val stack = mutableListOf<AppWebView>()
    var fileCallback: ValueCallback<Array<Uri>>? = null
    var photoUri: Uri? = null

    val current: AppWebView? get() = stack.lastOrNull()

    fun push(web: AppWebView) {
        stack.add(web)
        attach(web)
    }

    /** Closes the top window and shows the one below it. */
    fun pop() {
        if (stack.size <= 1) return
        val top = stack.removeAt(stack.lastIndex)
        top.destroy()
        attach(stack.last())
    }

    private fun attach(web: AppWebView) {
        val container = container ?: return
        container.post {
            (web.parent as? ViewGroup)?.removeView(web)
            container.removeAllViews()
            container.addView(web)
        }
    }
}

private fun Context.findActivity(): Activity? {
    var context: Context? = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

private fun createPhotoUri(context: Context): Uri {
    val dir = File(context.filesDir, "images").apply { if (!exists()) mkdirs() }
    val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".jpg"
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(dir, name))
}
