package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.CloudCacheRecovery
import com.example.ui.components.AppleTextAction
import com.example.ui.components.CurationGlassAction
import com.example.ui.components.LiquidGlassDialog
import com.example.ui.components.LiquidGlassDialogAction
import com.example.ui.components.LoadingSpinner
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.launch

/** No ViewModel or cloud listener is created behind this screen. */
@Composable
internal fun CloudCacheRecoveryScreen(onContinue: () -> Unit) {
    val context=LocalContext.current
    val theme=LocalIOS27Theme.current
    val scope=rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var repaired by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val interrupted = remember(context) { CloudCacheRecovery.isRepairInProgress(context) }
    Column(Modifier.fillMaxSize().background(theme.bgPrimary).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.Start) {
        Text(
            when {
                repaired -> "Sincronização preparada"
                interrupted -> "Retomar recuperação"
                else -> "Revisar sincronização"
            },
            style = MaterialTheme.typography.headlineMedium,
            color = theme.textPrimary,
            modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }
        )
        Spacer(Modifier.height(16.dp))
        Text(if(repaired)"Seu acervo foi preservado. Uma cópia de segurança ficou guardada neste aparelho. Ao continuar, os registros locais serão reconciliados com sua conta."
            else if (interrupted) "A revisão da fila de sincronização foi interrompida. Retome a recuperação para concluir a preparação dos registros locais."
            else "O armazenamento de sincronização cresceu muito e pode causar travamentos. Seu acervo continua salvo. Podemos guardar uma cópia de segurança e reconstruir essa fila.",
            color=theme.textSecondary,style=MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))
        if(busy) {
            LoadingSpinner(color=theme.accent)
            Spacer(Modifier.height(12.dp))
            Text("Preservando os dados e preparando a sincronização…", color = theme.textSecondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else if(repaired) CurationGlassAction("Continuar", onContinue, primary = true)
        else {
            CurationGlassAction(
                if (failed) "Tentar novamente" else if (interrupted) "Retomar recuperação" else "Preparar recuperação",
                onClick = { confirm = true }, primary = true
            )
            AppleTextAction(
                label = "Continuar sem reparar",
                onClick = { CloudCacheRecovery.continueWithoutRepair(); onContinue() },
                color = theme.accent
            )
        }
        if (failed) Text(
            "Não foi possível concluir a recuperação. Verifique o espaço disponível e tente novamente. Se a fila já tiver sido reconstruída, a cópia verificada está guardada no aparelho.",
            color = theme.textSecondary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
    if (confirm) {
        LiquidGlassDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Reconstruir a fila local?") },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassDialogAction(
                        label = "Criar cópia e reconstruir",
                        prominent = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = recover@{
                            if (busy) return@recover
                            confirm = false
                            busy = true
                            failed = false
                            scope.launch {
                                try {
                                    CloudCacheRecovery.repair(context)
                                    repaired = true
                                } catch (cancel: kotlinx.coroutines.CancellationException) {
                                    throw cancel
                                } catch (_: Exception) {
                                    failed = true
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    )
                    LiquidGlassDialogAction(
                        label = "Cancelar",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { confirm = false }
                    )
                }
            },
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Primeiro será guardada uma cópia privada do estado local e do banco de sincronização. Depois, a fila antiga do Firestore será substituída e os registros salvos no app serão reenviados. Operações antigas que existam apenas nessa fila, como exclusões ainda não confirmadas, podem precisar de revisão. Sua conta não será desconectada.",
                        color = theme.textSecondary
                    )
                }
            }
        )
    }
}
