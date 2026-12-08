package dev.tatarde.faxina.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tatarde.common.AppCard
import dev.tatarde.common.Bad
import dev.tatarde.common.Good
import dev.tatarde.common.Hint
import dev.tatarde.common.Muted
import dev.tatarde.common.ScreenTitle
import dev.tatarde.common.SectionTitle
import dev.tatarde.common.Surface2
import dev.tatarde.common.bytes
import dev.tatarde.faxina.FaxinaViewModel
import dev.tatarde.faxina.ScanState
import dev.tatarde.faxina.domain.Categorizer
import dev.tatarde.faxina.domain.Category
import dev.tatarde.faxina.domain.FileInfo
import dev.tatarde.faxina.domain.Kind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yy")
private fun date(ts: Long) = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(dateFmt)

@Composable
fun PermissionScreen() {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        ScreenTitle("Faxina")
        Hint("Pra achar o que tá ocupando espaço, o app precisa do \"acesso a todos os arquivos\".")
        AppCard {
            SectionTitle("O que ele mexe")
            Hint("• Downloads\n• Fotos, vídeos, áudios e documentos do WhatsApp\n\nNada mais. A câmera, a galeria e as conversas do WhatsApp não são tocadas. Nada é apagado sem tu revisar e confirmar.")
        }
        Button(
            onClick = {
                val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                runCatching { ctx.startActivity(i) }.onFailure {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Permitir acesso") }
        Hint("Na tela que abrir, liga a chave do Faxina e volta pra cá.")
    }
}

@Composable
fun HomeScreen(vm: FaxinaViewModel, onCategory: (Category) -> Unit, onReview: () -> Unit) {
    val scan by vm.scan.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Faxina") }
        item {
            AppCard {
                Row {
                    Text("${bytes(storage.free)} livres", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("de ${bytes(storage.total)}", color = Muted)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { storage.used.toFloat() / storage.total.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = if (storage.free < storage.total / 10) Bad else MaterialTheme.colorScheme.primary,
                    trackColor = Surface2,
                )
            }
        }

        when (val s = scan) {
            ScanState.Idle -> item {
                AppCard {
                    SectionTitle("Vamos ver o que dá pra jogar fora")
                    Hint("A análise lê Downloads e WhatsApp. Leva de segundos a alguns minutos, dependendo de quanta coisa tem.")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = vm::startScan, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Analisar") }
                }
            }
            is ScanState.Running -> item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(s.step, fontWeight = FontWeight.SemiBold)
                            if (s.count > 0) Hint("${s.count} arquivos")
                        }
                    }
                }
            }
            is ScanState.Done -> {
                val total = Categorizer.reclaimable(s.results)
                item {
                    AppCard {
                        Hint("Dá pra liberar até")
                        Text(bytes(total), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Hint("${s.fileCount} arquivos analisados")
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = vm::startScan) { Text("Analisar de novo") }
                    }
                }
                if (s.results.isEmpty()) item { Hint("Nada pra limpar. Tá tudo em ordem.") }
                items(s.results, key = { it.category.name }) { r ->
                    val sel = r.files.count { it.path in selected }
                    val selSize = r.files.filter { it.path in selected }.sumOf { it.size }
                    AppCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable { onCategory(r.category) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.category.label, fontWeight = FontWeight.SemiBold)
                                Hint("${r.files.size} arquivos")
                            }
                            Text(bytes(r.total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        if (sel > 0) Text("$sel marcados · ${bytes(selSize)}",
                            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    val selFiles = remember(selected, scan) { vm.selectedFiles() }
    if (selFiles.isNotEmpty()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
            Button(onClick = onReview, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Revisar ${selFiles.size} arquivos · ${bytes(selFiles.sumOf { it.size })}")
            }
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "voltar") }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable
fun CategoryScreen(vm: FaxinaViewModel, category: Category, onBack: () -> Unit) {
    val scan by vm.scan.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val loader = rememberLoader()
    var bySize by remember { mutableStateOf(true) }
    val result = remember(scan) { vm.result(category) }
    val files = remember(result, bySize) {
        result?.files.orEmpty().let { l -> if (bySize) l.sortedByDescending { it.size } else l.sortedBy { it.modified } }
    }
    val allOn = files.isNotEmpty() && files.all { it.path in selected }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(category.label, onBack) {
            TextButton(onClick = { vm.setAll(files, !allOn) }) { Text(if (allOn) "Desmarcar" else "Marcar tudo") }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Hint(category.description)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Hint("Ordem:")
                TextButton(onClick = { bySize = true }) { Text("maiores", fontWeight = if (bySize) FontWeight.Bold else null) }
                TextButton(onClick = { bySize = false }) { Text("mais antigos", fontWeight = if (!bySize) FontWeight.Bold else null) }
            }
        }

        if (category == Category.DUPLICATES) {
            DuplicateList(vm, selected, loader)
        } else {
            val visual = files.isNotEmpty() && files.count { it.kind == Kind.IMAGE || it.kind == Kind.VIDEO } > files.size / 2
            LazyVerticalGrid(
                columns = if (visual) GridCells.Adaptive(108.dp) else GridCells.Fixed(1),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(files, key = { it.path }) { f ->
                    if (visual) GridTile(f, f.path in selected, loader) { vm.toggle(f.path) }
                    else FileRow(f, f.path in selected, loader) { vm.toggle(f.path) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun DuplicateList(vm: FaxinaViewModel, selected: Set<String>, loader: coil3.ImageLoader) {
    val scan by vm.scan.collectAsStateWithLifecycle()
    val groups = (scan as? ScanState.Done)?.dups.orEmpty()
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(groups, key = { it.keep.path }) { g ->
            AppCard {
                Hint("${g.extras.size + 1} cópias de ${bytes(g.keep.size)}")
                Spacer(Modifier.height(6.dp))
                FileRow(g.keep, checked = false, loader = loader, locked = true, onClick = {})
                g.extras.forEach { f -> FileRow(f, f.path in selected, loader) { vm.toggle(f.path) } }
            }
        }
    }
}

@Composable
private fun GridTile(f: FileInfo, checked: Boolean, loader: coil3.ImageLoader, onClick: () -> Unit) {
    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)) {
        Thumb(f, loader, 200.dp, Modifier.fillMaxSize())
        Box(Modifier.fillMaxWidth().align(Alignment.BottomStart).background(Color(0x99000000)).padding(4.dp)) {
            Text(bytes(f.size), style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
        Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { Check(checked) }
    }
}

@Composable
private fun Check(checked: Boolean) = Icon(
    if (checked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
    if (checked) "marcado" else "não marcado",
    tint = if (checked) MaterialTheme.colorScheme.primary else Color.White,
)

@Composable
private fun FileRow(
    f: FileInfo, checked: Boolean, loader: coil3.ImageLoader, locked: Boolean = false, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = !locked, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(f, loader, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Hint("${bytes(f.size)} · ${date(f.modified)}${if (locked) " · essa fica" else ""}")
        }
        if (locked) Icon(Icons.Outlined.Lock, "fica", tint = Good) else Check(checked)
    }
}

@Composable
fun ReviewScreen(vm: FaxinaViewModel, onBack: () -> Unit, onDeleted: () -> Unit) {
    val selected by vm.selected.collectAsStateWithLifecycle()
    val files = remember(selected) { vm.selectedFiles().sortedByDescending { it.size } }
    val loader = rememberLoader()
    var confirm by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("Revisar", onBack)
        Hint("Toca num arquivo pra tirar da lista. Isso apaga de vez, sem lixeira.", Modifier.padding(horizontal = 16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(files, key = { it.path }) { f -> GridTile(f, true, loader) { vm.toggle(f.path) } }
        }
        Button(
            onClick = { confirm = true },
            enabled = files.isNotEmpty() && !deleting,
            colors = ButtonDefaults.buttonColors(containerColor = Bad),
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
        ) {
            if (deleting) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text("Apagar ${files.size} arquivos · ${bytes(files.sumOf { it.size })}")
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Apagar de vez?") },
            text = { Text("${files.size} arquivos, ${bytes(files.sumOf { it.size })}. Não tem como desfazer.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    deleting = true
                    vm.deleteSelected { deleting = false; onDeleted() }
                }) { Text("Apagar", color = Bad) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun ResultScreen(vm: FaxinaViewModel, onDone: () -> Unit) {
    val r by vm.lastResult.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.CheckCircle, null, tint = Good, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(16.dp))
        Text("Liberou ${bytes(r?.freed ?: 0)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Hint("Agora tem ${bytes(storage.free)} livres.")
        val failed = r?.failed.orEmpty()
        if (failed.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("${failed.size} arquivos não puderam ser apagados.", color = Bad)
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onDone) { Text("Voltar") }
    }
}
