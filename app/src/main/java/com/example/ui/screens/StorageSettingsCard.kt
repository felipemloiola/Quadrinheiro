package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StorageMaintenance
import com.example.data.StorageUsage
import com.example.ui.components.contentMaterialSurface
import com.example.ui.components.CurationGlassAction
import com.kyant.shapes.ContinuousRoundedRectangle
import com.example.ui.theme.LocalIOS27Theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun StorageSettingsCard(
    measureStorage: (Context) -> StorageUsage = {
        StorageMaintenance.autoCompactIfNeeded(it)
        StorageMaintenance.usage(it)
    },
    buildDiagnostic: (Context, StorageUsage) -> String = StorageMaintenance::buildSanitizedDiagnosticReport,
    copyDiagnostic: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val theme = LocalIOS27Theme.current
    val scope = rememberCoroutineScope()
    var usage by remember { mutableStateOf<StorageUsage?>(null) }
    var measuring by remember { mutableStateOf(true) }
    var measurementAttempt by remember { mutableIntStateOf(0) }
    var measurementFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var diagnosticCopied by remember { mutableStateOf(false) }
    var diagnosticBusy by remember { mutableStateOf(false) }
    var diagnosticError by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(context, measurementAttempt) {
        measuring = true
        measurementFailed = false
        try {
            usage = withContext(Dispatchers.IO) { measureStorage(context) }
        }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { measurementFailed = true }
        finally { measuring = false }
    }
    Column(Modifier.fillMaxWidth().contentMaterialSurface(ContinuousRoundedRectangle(24.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Neste aparelho", color = theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        val current = usage
        if (current != null) {
            Text("Cache: ${StorageMaintenance.formatBytes(current.cacheBytes)}", color = theme.textSecondary, fontSize = 13.sp)
            Text("Dados locais: ${StorageMaintenance.formatBytes(current.localBytes)}", color = theme.textSecondary, fontSize = 13.sp)
            HorizontalDivider(color = theme.divider)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("storage_details")
                    .semantics { stateDescription = if (expanded) "Expandido" else "Recolhido" }
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (expanded) "Ocultar detalhes" else "Ver detalhes", Modifier.weight(1f),
                    color = theme.textPrimary, fontSize = 15.sp)
                Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null,
                    tint = theme.textSecondary)
            }
            if (expanded) {
                current.categories.forEach { (label, size) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(label, Modifier.weight(1f), color = theme.textSecondary, fontSize = 12.sp)
                        Text(StorageMaintenance.formatBytes(size), color = theme.textPrimary, fontSize = 12.sp)
                    }
                }
                if (current.largestItems.isNotEmpty()) {
                    Text("Maiores itens locais", color = theme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    current.largestItems.forEach { item ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(StorageMaintenance.formatBytes(item.bytes), color = theme.textPrimary, fontSize = 12.sp)
                            Text(item.path, color = theme.textSecondary, fontSize = 10.sp, maxLines = 2)
                        }
                    }
                    Text("A lista contém apenas caminhos e tamanhos; nenhum arquivo foi aberto ou enviado.", color = theme.textSecondary, fontSize = 11.sp)
                }
                CurationGlassAction(
                    label = when {
                        diagnosticBusy -> "Preparando diagnóstico…"
                        diagnosticCopied -> "Diagnóstico copiado (sem dados pessoais)"
                        else -> "Copiar diagnóstico técnico"
                    },
                    enabled = !diagnosticBusy,
                    onClick = copy@{
                        if (diagnosticBusy || busy) return@copy
                        diagnosticBusy = true
                        diagnosticCopied = false
                        diagnosticError = false
                        scope.launch {
                            try {
                                val report = withContext(Dispatchers.IO) { buildDiagnostic(context, current) }
                                if (copyDiagnostic != null) copyDiagnostic(report)
                                else clipboard.setText(androidx.compose.ui.text.AnnotatedString(report))
                                diagnosticCopied = true
                            }
                            catch (cancel: CancellationException) { throw cancel }
                            catch (_: Exception) { diagnosticError = true }
                            finally { diagnosticBusy = false }
                        }
                    },
                    modifier = Modifier.testTag("copy_storage_diagnostic")
                )
                if (diagnosticError) Text("Não foi possível copiar o diagnóstico. Tente novamente.",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = theme.textSecondary, fontSize = 12.sp)
                Text("Os valores podem mudar durante a sincronização. O aplicativo instalado não está incluído.", color = theme.textSecondary, fontSize = 12.sp)
            }
        } else if (measuring) {
            Text("Calculando uso do armazenamento…", color = theme.textSecondary, fontSize = 13.sp)
        } else if (measurementFailed) {
            Text("Não foi possível medir o armazenamento.", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = theme.textSecondary, fontSize = 13.sp)
            CurationGlassAction("Tentar medir novamente", onClick = { measurementAttempt++ })
        }
        Text(error ?: "A coleção, suas contas e os backups são preservados.", color = theme.textSecondary, fontSize = 12.sp)
        Text(if (busy) "Limpando…" else "Limpar cache", color = theme.accent, fontSize = 15.sp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("clear_recoverable_cache")
                .clickable(enabled = !busy && !measuring && !diagnosticBusy, role = Role.Button) clean@{
                    if (busy || measuring || diagnosticBusy) return@clean
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            usage = withContext(Dispatchers.IO) { StorageMaintenance.clearRecoverable(context); StorageMaintenance.usage(context) }
                            diagnosticCopied = false
                            measurementFailed = false
                        }
                        catch (cancel: CancellationException) { throw cancel }
                        catch (_: Exception) { error = "Não foi possível concluir a limpeza. Tente novamente." }
                        finally { busy = false }
                    }
                }.padding(vertical = 12.dp))
    }
}
