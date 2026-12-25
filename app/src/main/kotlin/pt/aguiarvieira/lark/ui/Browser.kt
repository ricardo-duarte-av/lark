package pt.aguiarvieira.lark.ui

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.api.Credentials
import pt.aguiarvieira.lark.data.api.basicAuth
import pt.aguiarvieira.lark.data.api.isSameOrigin

/** Opens a page in a browser, and never in Lark, which handles some of the links itself. */
fun Context.openBrowser(url: String) {
    if (url.toHttpUrlOrNull() == null) return
    val uri = url.toUri()
    try {
        val browser = CustomTabsClient.getPackageName(this, null)
        if (browser != null) {
            val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
            tab.intent.setPackage(browser)
            tab.launchUrl(this, uri)
        } else {
            val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            startActivity(intent.setData(uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
    }
}

fun Context.shareText(text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(intent, null))
}

fun Context.download(url: HttpUrl, instance: HttpUrl, credentials: Credentials?, extension: String) {
    val request = DownloadManager.Request(url.toString().toUri())
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(
            Environment.DIRECTORY_DOWNLOADS,
            "lark-${System.currentTimeMillis()}.$extension",
        )
    if (credentials != null && url.isSameOrigin(instance)) {
        request.addRequestHeader("Authorization", basicAuth(credentials))
    }
    getSystemService(DownloadManager::class.java).enqueue(request)
    Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show()
}
