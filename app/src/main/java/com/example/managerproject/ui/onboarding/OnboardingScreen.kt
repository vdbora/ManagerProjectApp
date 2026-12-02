package com.example.managerproject.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.managerproject.ui.AppViewModelProvider
import com.example.managerproject.ui.theme.statusColors
import kotlinx.coroutines.launch

/** One onboarding page: picture, title, text, and its accent colours. */
private data class OnboardingPage(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val accent: @Composable () -> Color,
    val container: @Composable () -> Color,
)

private val pages = listOf(
    OnboardingPage(
        icon = Icons.Filled.Dashboard,
        title = "Organise work on boards",
        text = "Create a board for every project. The To Do, In Progress and Done columns are added for you.",
        accent = { MaterialTheme.colorScheme.primary },
        container = { MaterialTheme.colorScheme.primaryContainer },
    ),
    OnboardingPage(
        icon = Icons.Filled.TaskAlt,
        title = "Track every task",
        text = "Cards have a description, priority and due date. Move them between columns or mark them done.",
        accent = { MaterialTheme.statusColors.inProgress.main },
        container = { MaterialTheme.statusColors.inProgress.container },
    ),
    OnboardingPage(
        icon = Icons.Filled.PhotoCamera,
        title = "Attach photos",
        text = "Take a photo of a whiteboard, sketch or receipt with the camera and attach it to a card.",
        accent = { MaterialTheme.statusColors.todo.main },
        container = { MaterialTheme.statusColors.todo.container },
    ),
    OnboardingPage(
        icon = Icons.Filled.Sensors,
        title = "Smart helpers",
        text = "Shake the phone to undo a delete, let the light sensor choose the theme, and get reminders before cards are due.",
        accent = { MaterialTheme.statusColors.done.main },
        container = { MaterialTheme.statusColors.done.container },
    ),
)

/**
 * Welcome pages shown on the first launch (and again from Settings).
 * [onFinished] is called after the "seen" flag is saved in DataStore.
 */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    OnboardingContent(onFinish = { viewModel.complete(onFinished) })
}

@Composable
fun OnboardingContent(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Skip (hidden on the last page, where "Get started" does the same)
            Box(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp)) {
                if (!isLastPage) {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.align(Alignment.CenterEnd).testTag("onboarding_skip"),
                    ) { Text("Skip") }
                }
            }

            // Swipe left / right between the pages
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { index ->
                PageContent(pages[index])
            }

            // Bottom bar: page dots + Next / Get started
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageIndicator(count = pages.size, current = pagerState.currentPage)
                Spacer(Modifier.weight(1f))
                if (isLastPage) {
                    Button(onClick = onFinish, modifier = Modifier.testTag("onboarding_get_started")) {
                        Text("Get started")
                    }
                } else {
                    Button(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        modifier = Modifier.testTag("onboarding_next"),
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Portrait: picture above the text. Landscape (wider than tall): picture on the left,
 * text on the right, so nothing has to scroll on a short screen.
 */
@Composable
private fun PageContent(page: OnboardingPage) {
    val accent = page.accent()
    val container = page.container()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        val landscape = maxWidth > maxHeight
        val pictureSize = if (landscape) minOf(maxHeight * 0.7f, 200.dp) else minOf(maxWidth * 0.6f, 240.dp)
        if (landscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(40.dp),
                modifier = Modifier.widthIn(max = 720.dp),
            ) {
                Illustration(page.icon, accent, container, pictureSize)
                PageText(page, TextAlign.Start, Modifier.weight(1f))
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 480.dp),
            ) {
                Illustration(page.icon, accent, container, pictureSize)
                Spacer(Modifier.height(40.dp))
                PageText(page, TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Illustration(icon: ImageVector, accent: Color, container: Color, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).background(container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
private fun PageText(page: OnboardingPage, align: TextAlign, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            page.title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            page.text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Dots: the current page is a wider orange pill, the others small grey dots (animated). */
@Composable
private fun PageIndicator(count: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 24.dp else 8.dp, label = "dotWidth")
            val color by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                label = "dotColor",
            )
            Box(Modifier.size(width = width, height = 8.dp).background(color, CircleShape))
        }
    }
}
