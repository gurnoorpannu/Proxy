package com.proxy.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.proxy.app.ui.DialScreen
import com.proxy.app.ui.ProxyTheme
import com.proxy.app.ui.RecordingsScreen
import com.proxy.app.ui.SetupScreen

private enum class Page(val title: String) { SETUP("Setup"), DIAL("Dial"), RECORDINGS("Recordings") }

class MainActivity : ComponentActivity() {
    private var number by mutableStateOf("")
    private var page by mutableStateOf(Page.SETUP)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            showNumberFrom(intent)
        } else {
            number = savedInstanceState.getString(NUMBER, "")
            page = Page.entries[savedInstanceState.getInt(PAGE)]
        }
        setContent {
            ProxyTheme {
                Scaffold(
                    topBar = {
                        Column(Modifier.statusBarsPadding()) {
                            PrimaryTabRow(selectedTabIndex = page.ordinal) {
                                Page.entries.forEach {
                                    Tab(selected = page == it, onClick = { page = it }, text = { Text(it.title) })
                                }
                            }
                        }
                    },
                ) { insets ->
                    Column(
                        Modifier
                            .padding(insets)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (page) {
                            Page.SETUP -> SetupScreen()
                            Page.DIAL -> DialScreen(number, onNumberChange = { number = it })
                            Page.RECORDINGS -> RecordingsScreen()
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
