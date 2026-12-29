package com.hiago.forja

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import com.hiago.forja.ui.ForjaNav
import com.hiago.forja.ui.theme.ForjaTheme
import com.hiago.forja.widget.ForjaWidget
import kotlinx.coroutines.flow.MutableStateFlow

/** Pedido vindo do botão do widget: ação + id. */
data class WidgetLaunch(val action: String, val id: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // o app é sempre escuro: ícones claros na barra de status e na de navegação, mesmo com o celular no tema claro
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (savedInstanceState == null) readWidget(intent)
        setContent { ForjaTheme { ForjaNav() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readWidget(intent)
    }

    private fun readWidget(intent: Intent?) {
        val action = intent?.getStringExtra(ForjaWidget.EXTRA_ACTION) ?: return
        pendingWidget.value = WidgetLaunch(action, intent.getLongExtra(ForjaWidget.EXTRA_ID, 0))
        intent.removeExtra(ForjaWidget.EXTRA_ACTION)
    }

    companion object {
        val pendingWidget = MutableStateFlow<WidgetLaunch?>(null)
    }
}
