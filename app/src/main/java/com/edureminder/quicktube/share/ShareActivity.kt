package com.edureminder.quicktube.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import com.edureminder.quicktube.MainActivity
import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.common.Platform
import com.edureminder.quicktube.core.common.Urls

/** Share target for YouTube links: open the shared video or channel directly in DUO Tube. */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openFrom(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: Intent) {
        val links = Urls.extractUrls(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        val url = links.singleOrNull()
        if (url == null) {
            Toast.makeText(this, "Share one YouTube link at a time", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (AdultContentFilter.isBlockedUrlOrText(url) || Urls.platformOf(url) != Platform.YOUTUBE) {
            Toast.makeText(this, "DUO Tube supports YouTube links only", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(Urls.normalize(url)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
        finish()
    }
}
