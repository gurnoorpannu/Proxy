package com.proxy.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.proxy.app.ui.DialScreen
import com.proxy.app.ui.ProxyTheme
import com.proxy.app.ui.Queue
import com.proxy.app.ui.QueueDots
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
                    topBar = { TopBar(page, onPage = { page = it }) },
                ) { insets ->
                    Column(
                        Modifier
                            .padding(insets)
                            .consumeWindowInsets(insets)
                            .imePadding()
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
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

@Composable
private fun TopBar(page: Page, onPage: (Page) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One line only, so the name is left out where long tab names or large text would cut it.
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            maxLines = 1,
        ) {
            QueueDots(Queue.RESTING, 22.dp)
            Text(stringResource(R.string.app_name), maxLines = 1, softWrap = false, style = MaterialTheme.typography.titleLarge)
        }
        Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerHigh) {
            Row(Modifier.padding(4.dp).selectableGroup()) {
                Page.entries.forEach {
                    val isOpen = it == page
                    Box(
                        Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(if (isOpen) colors.surfaceContainerHighest else Color.Transparent)
                            .selectable(selected = isOpen, role = Role.Tab) { onPage(it) }
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(it.title),
                            color = if (isOpen) colors.onSurface else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
