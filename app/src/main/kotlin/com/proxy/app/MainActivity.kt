package com.proxy.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.proxy.app.ui.DialScreen
import com.proxy.app.ui.ProxyTheme
import com.proxy.app.ui.SetupScreen
import com.proxy.app.ui.isSetUp

private enum class Page(@param:StringRes val title: Int) { SETUP(R.string.tab_setup), DIAL(R.string.tab_call) }

class MainActivity : ComponentActivity() {
    private var number by mutableStateOf("")
    private var page by mutableStateOf(Page.SETUP)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            if (isSetUp(this)) page = Page.DIAL
            showNumberFrom(intent)
        } else {
            number = savedInstanceState.getString(NUMBER, "")
            page = Page.entries.getOrElse(savedInstanceState.getInt(PAGE)) { Page.SETUP }
        }
        setContent {
            ProxyTheme {
                Scaffold(
                    topBar = {
                        Column(Modifier.statusBarsPadding()) {
                            PrimaryTabRow(selectedTabIndex = page.ordinal) {
                                Page.entries.forEach {
                                    Tab(selected = page == it, onClick = { page = it }, text = { Text(stringResource(it.title), style = MaterialTheme.typography.titleMedium) })
                                }
                            }
                        }
                    },
                ) { insets ->
                    Column(
                        Modifier
                            .padding(insets)
                            .consumeWindowInsets(insets)
                            .imePadding()
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (page) {
                            Page.SETUP -> SetupScreen()
                            Page.DIAL -> DialScreen(number, onNumberChange = { number = it })
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showNumberFrom(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(NUMBER, number)
        outState.putInt(PAGE, page.ordinal)
    }

    /** Fills in the number from another app. The call still needs a tap. */
    private fun showNumberFrom(intent: Intent) {
        if (intent.action != Intent.ACTION_DIAL) return
        number = intent.data?.schemeSpecificPart.orEmpty()
        page = Page.DIAL
    }

    private companion object {
        const val NUMBER = "number"
        const val PAGE = "page"
    }
}
