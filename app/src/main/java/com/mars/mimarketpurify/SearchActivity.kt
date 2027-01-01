package com.mars.mimarketpurify

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.mars.mimarketpurify.MiuiX
import com.mars.mimarketpurify.ui.ModuleTheme
import com.mars.mimarketpurify.ui.components.BackArrow
import com.mars.mimarketpurify.ui.components.settingsClickable
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.res.stringResource
import com.mars.mimarketpurify.R

class SearchActivity : ComponentActivity() {

    companion object {
        fun intent(context: Context): Intent = Intent(context, SearchActivity::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = useDarkTheme()
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(MiuiX.bg(dark)))
        WindowCompat.getInsetsController(window, window.decorView)
            ?.isAppearanceLightStatusBars = !dark
        setContent {
            ModuleTheme {
                SearchScreen(activity = this@SearchActivity)
            }
        }
    }
}

private val categoryColors = mapOf(
    "cat_ad" to Color(0xFFE53935),
    "cat_mine" to Color(0xFF1E88E5),
    "cat_tabs" to Color(0xFF43A047),
    "cat_misc" to Color(0xFFF57C00),
    "cat_floating" to Color(0xFF8E24AA),
    "cat_enhance" to Color(0xFF5E35B1),
    "cat_theme" to Color(0xFF00897B),
)

@Composable
private fun SearchScreen(activity: SearchActivity) {
    val colors = MiuixTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val results = remember(query) { FeatureRegistry.search(query) }
    val isSearching = query.isNotBlank()

    var recommendSeed by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            recommendSeed = System.currentTimeMillis()
        }
    }
    val recommendations = remember(recommendSeed) {
        FeatureRegistry.recommendByCategory(count = 10, seed = recommendSeed)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        SearchTopBar(query = query, onQueryChange = { query = it }, onBack = { activity.finish() })

        if (isSearching) {
            if (results.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = stringResource(R.string.ui_search_no_result), style = MiuixTheme.textStyles.body1, color = colors.onSurfaceVariantSummary)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(results) { feature ->
                        FeatureSearchCard(feature = feature) {
                            activity.startActivity(SubSettingsActivity.intent(activity, feature.page, feature.key))
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = { GridItemSpan(2) }) {
                    Text(
                        text = stringResource(R.string.ui_feature_recommend),
                        style = MiuixTheme.textStyles.title3,
                        color = colors.onSurface,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                items(recommendations) { feature ->
                    FeatureSearchCard(feature = feature) {
                        activity.startActivity(SubSettingsActivity.intent(activity, feature.page, feature.key))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTopBar(query: String, onQueryChange: (String) -> Unit, onBack: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(50))
                .settingsClickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            BackArrow(colors.onSurface, Modifier.size(20.dp))
        }
        Box(
            modifier = Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(MiuiX.CORNER_CONTAINER.dp))
                .background(colors.surfaceContainer).padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) Text(text = stringResource(R.string.ui_search_hint), style = MiuixTheme.textStyles.body1, color = colors.onSurfaceVariantSummary)
            TextField(
                value = query, onValueChange = onQueryChange, singleLine = true,
                // 显式左对齐：避免 MiuiX body1 默认居中导致光标落在「搜/索」之间
                textStyle = MiuixTheme.textStyles.body1.copy(textAlign = TextAlign.Start),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = colors.primary, focusedTextColor = colors.onSurface, unfocusedTextColor = colors.onSurface,
                ),
                trailingIcon = {
                    if (query.isNotBlank()) Text(text = "✕", fontSize = 16.sp, color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.clickable { onQueryChange("") }.padding(8.dp))
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun FeatureSearchCard(feature: FeatureRegistry.Feature, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val catColor = categoryColors[feature.category] ?: colors.primary
    Column(
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer)
            .clickable { onClick() }.padding(14.dp),
    ) {
        Box(modifier = Modifier.size(width = 32.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(catColor))
        Spacer(Modifier.height(10.dp))
        Text(text = stringResource(feature.titleRes), style = MiuixTheme.textStyles.body1, color = colors.onSurface, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(text = stringResource(feature.summaryRes), style = MiuixTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary, maxLines = 2, lineHeight = 15.sp)
        Spacer(Modifier.height(8.dp))
        Text(text = stringResource(FeatureRegistry.categoryTitles[feature.category] ?: R.string.sec_features), fontSize = 10.sp, color = catColor)
    }
}
