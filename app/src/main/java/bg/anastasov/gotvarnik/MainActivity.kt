package bg.anastasov.gotvarnik

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import bg.anastasov.gotvarnik.ui.App
import bg.anastasov.gotvarnik.ui.AppModel

class MainActivity : ComponentActivity() {

    private lateinit var model: AppModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        model = shared ?: AppModel(applicationContext, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)).also { shared = it }
        setContent { App(model) }
        if (savedInstanceState == null) handleIntent(intent)
    }

    companion object {
        /** Един модел за целия процес – оцелява при завъртане на екрана. */
        private var shared: AppModel? = null
        const val OPEN_SHOP = "bg.anastasov.gotvarnik.OPEN_SHOP"
    }

    override fun onResume() {
        super.onResume()
        model.reloadState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIntent(i: Intent?) {
        if (i == null) return
        when (i.action) {
            Intent.ACTION_SEND -> {
                val stream: Uri? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)
                val text = i.getStringExtra(Intent.EXTRA_TEXT)
                when {
                    stream != null && (i.type ?: "").startsWith("image/") -> model.importPhoto(stream)
                    stream != null -> model.importUris(listOf(stream))
                    !text.isNullOrBlank() -> model.importText(text)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list: List<Uri> = (if (Build.VERSION.SDK_INT >= 33) i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableArrayListExtra(Intent.EXTRA_STREAM)) ?: arrayListOf()
                if ((i.type ?: "").startsWith("image/")) model.importPhotos(list) else model.importUris(list)
            }
            Intent.ACTION_VIEW -> i.data?.let { model.importUris(listOf(it)) }
            OPEN_SHOP -> model.open(bg.anastasov.gotvarnik.ui.Screen.Shop)
        }
        i.action = null
    }
}
