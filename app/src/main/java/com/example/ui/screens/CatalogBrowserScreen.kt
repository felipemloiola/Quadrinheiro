package com.example.ui.screens

import com.example.ui.components.LoadingSpinner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CatalogWindow
import com.example.data.MultiApiSearchEngine
import com.example.model.ComicEntry
import com.example.ui.components.BookCover
import com.example.ui.components.FullScreenDialogWindow
import com.example.ui.components.rememberDialogBackProgress
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun CatalogBrowserDialog(universe:String,onClose:()->Unit,onComic:(ComicEntry)->Unit){
    val t=LocalIOS27Theme.current
    val contentDensity = LocalDensity.current
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
        FullScreenDialogWindow()
        CompositionLocalProvider(LocalDensity provides contentDensity) {
        val state=rememberLazyGridState()
        val window=remember{CatalogWindow()}
        val engine=remember{MultiApiSearchEngine()}
        val scope=rememberCoroutineScope()
        var entries by remember{mutableStateOf(emptyList<ComicEntry>())}
        var busy by remember{mutableStateOf(false)}
        var error by remember{mutableStateOf(false)}
        fun load(){
            if(busy||!window.hasMore)return
            busy=true;error=false
            scope.launch{
                try {
                    window.accept(engine.fetchCatalogPage(window.nextPage, universe))
                    entries = window.items
                    error = window.retryPending
                }
                catch(cancel:CancellationException){throw cancel}
                catch(_:Exception){error=true}
                finally{busy=false}
            }
        }
        LaunchedEffect(Unit){load()}
        LaunchedEffect(entries.size,busy,error){
            if(!busy&&!error&&window.hasMore&&window.autoLoad)snapshotFlow{state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1}.collect {last->
                if(last>=entries.size-6)load()
            }
        }
        val backCollapsed by rememberScrollCollapsed(state)
    val backFraction = rememberScrollEdgeFraction(state)
    val navigationGlass = rememberNavigationGlass()
        val backProgress = rememberDialogBackProgress(onClose = onClose)
        BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * backProgress.value }
            .background(t.bgPrimary).windowInsetsPadding(WindowInsets.systemBars).testTag("catalog_browser")){
            val minCellWidth = 96.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            val columnCount = ((maxWidth - 28.dp) / (minCellWidth + 12.dp)).toInt().coerceIn(1, 3)
            LazyVerticalGrid(columns=GridCells.Fixed(columnCount),state=state,modifier=Modifier.fillMaxSize().then(navigationGlass.content),
                contentPadding=PaddingValues(start=20.dp,end=20.dp,top=68.dp,bottom=20.dp),
                horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(20.dp)){
                item(span={GridItemSpan(maxLineSpan)}) {
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("Catálogo",color=t.textPrimary,fontSize=32.sp,fontWeight=FontWeight.Bold)
                        Text("Edições para descobrir e registrar.",color=t.textSecondary,fontSize=14.sp)
                    }
                }
                items(entries,key={it.id}){comic->Column(Modifier.clickable{onComic(comic)},verticalArrangement=Arrangement.spacedBy(8.dp)){
                    BookCover(comic.coverUrl,comic.displayTitle,spine3d=false,modifier=Modifier.fillMaxWidth().aspectRatio(2f/3f))
                    Text(comic.displayTitle,color=t.textPrimary,fontSize=12.sp,
                        maxLines=if (columnCount == 3) 2 else Int.MAX_VALUE,overflow=TextOverflow.Ellipsis)
                    Text(comic.releaseYear.toString(),color=t.textSecondary,fontSize=11.sp)
                }}
                item(span={GridItemSpan(maxLineSpan)}){
                    Box(Modifier.fillMaxWidth().padding(vertical=20.dp),contentAlignment=androidx.compose.ui.Alignment.Center){
                        if(busy)LoadingSpinner(Modifier.size(24.dp),color=t.accent,strokeWidth=2.dp)
                        else if(error||(!window.autoLoad&&window.hasMore))TextButton(onClick={load()}){Text(if(error)"Tentar novamente" else "Carregar mais",color=t.accent)}
                        else if(entries.isEmpty())Text("Nenhuma edição disponível agora.",color=t.textSecondary)
                    }
                }
            }
            SettingsBackButton(onClose, Modifier.align(Alignment.TopStart).padding(start=20.dp,top=12.dp),
                backdrop = navigationGlass.backdrop, collapsed=backCollapsed,label="Perfil", collapseFraction = { backFraction.value })
        }
        }
    }
}
