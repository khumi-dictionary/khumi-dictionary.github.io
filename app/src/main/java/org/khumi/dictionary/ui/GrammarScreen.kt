package org.khumi.dictionary.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

internal sealed class GBlock {
    class H(val text: String) : GBlock()
    class P(val text: String) : GBlock()
    class Table(val rows: List<List<String>>) : GBlock()
}
internal class GChapter(val title: String, val blocks: List<GBlock>)
internal class Grammar(val title: String, val my: String, val note: String, val credit: String, val chapters: List<GChapter>)

internal fun loadGrammar(ctx: Context): Grammar? = runCatching {
    val o = JSONObject(ctx.assets.open("grammar.json").bufferedReader().use { it.readText() })
    val cs = o.getJSONArray("chapters")
    Grammar(o.optString("title"), o.optString("my"), o.optString("note"), o.optString("credit"), (0 until cs.length()).map { i ->
        val c = cs.getJSONObject(i); val bs = c.getJSONArray("blocks")
        GChapter(c.optString("title"), (0 until bs.length()).map { k ->
            val b = bs.getJSONObject(k)
            when (b.optString("t")) {
                "h" -> GBlock.H(b.optString("text"))
                "table" -> { val rs = b.getJSONArray("rows"); GBlock.Table((0 until rs.length()).map { r -> val row = rs.getJSONArray(r); (0 until row.length()).map { row.getString(it) } }) }
                else -> GBlock.P(b.optString("text"))
            }
        })
    }).takeIf { it.chapters.isNotEmpty() }
}.getOrNull()

private fun bold(s: String): AnnotatedString = buildAnnotatedString {
    s.split("**").forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part) }
}

private val Navy = Color(0xFF0B2454)

private class GSec(val title: String, val blocks: List<GBlock>)
private val numHead = Regex("^\\*\\*\\d+\\.")
private fun isHead(b: GBlock) = b is GBlock.H || (b is GBlock.P && numHead.containsMatchIn(b.text))
private fun headText(b: GBlock) = (if (b is GBlock.H) b.text else (b as GBlock.P).text).replace("**", "")
/** Splits a part into topics at its headings; a heading with no table joins the next topic. */
private fun sections(c: GChapter): Pair<List<GBlock>, List<GSec>> {
    val intro = mutableListOf<GBlock>(); val raw = mutableListOf<Pair<GBlock, MutableList<GBlock>>>()
    c.blocks.forEach { b -> if (isHead(b)) raw.add(b to mutableListOf()) else if (raw.isNotEmpty()) raw.last().second.add(b) else intro.add(b) }
    val out = mutableListOf<GSec>(); val carry = mutableListOf<GBlock>()
    raw.forEachIndexed { i, (h, bs) ->
        if (bs.none { it is GBlock.Table } && i + 1 < raw.size) { carry.add(GBlock.H(headText(h))); carry.addAll(bs) }
        else { out.add(GSec(headText(h).replace(Regex("^\\d+\\.\\s*"), ""), carry.toList() + bs)); carry.clear() }
    }
    return intro to out
}

@Composable
private fun GBlocks(blocks: List<GBlock>) {
    blocks.forEach { b ->
        when (b) {
            is GBlock.H -> Text(b.text, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = if (androidx.compose.foundation.isSystemInDarkTheme()) MaterialTheme.colorScheme.primary else Navy, modifier = Modifier.padding(top = 10.dp))
            is GBlock.P -> Text(bold(b.text), fontFamily = Times, fontSize = 17.sp)
            is GBlock.Table -> GTable(b)
        }
    }
}

@Composable
private fun TopicCard(n: Int, title: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("$n", color = Red, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.width(32.dp))
            Text(title, fontFamily = Times, fontSize = 18.sp)
        }
    }
}

/** Grammar: the Khumi Grammar Rules (Khumi Newsbox), part by part. */
@Composable
internal fun GrammarPractice() {
    val ctx = LocalContext.current
    val g = remember { loadGrammar(ctx) }
    if (g == null) { Text("The grammar is not available."); return }
    var idx by rememberSaveable { mutableIntStateOf(-1) }
    val c = g.chapters.getOrNull(idx)
    if (c == null) {
        Text("Grammar · သဒ္ဒါ", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Text("${g.title} · ${g.my}", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        if (g.note.isNotBlank()) Text(g.note, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (g.credit.isNotBlank()) Text(g.credit + ".", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        g.chapters.forEachIndexed { i, ch -> TopicCard(i + 1, ch.title) { idx = i } }
        return
    }
    var sec by rememberSaveable(idx) { mutableIntStateOf(-1) }
    val (intro, secs) = remember(idx) { sections(c) }
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    Text(c.title, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 26.sp)
    val partLine = "Part ${idx + 1} of ${g.chapters.size} · ${g.title}"
    val nextPart: @Composable () -> Unit = { if (idx + 1 < g.chapters.size) Button(onClick = { idx += 1 }, modifier = Modifier.padding(start = 8.dp)) { Text("Next part →") } }
    if (secs.size < 2) {
        Text(partLine, fontSize = 13.sp, color = sub)
        GBlocks(c.blocks)
        if (g.credit.isNotBlank()) Text(g.credit + ".", fontSize = 13.sp, color = sub)
        Row { OutlinedButton(onClick = { idx = -1 }) { Text("← All parts") }; nextPart() }
    } else if (sec !in secs.indices) {
        Text("$partLine · ${secs.size} topics", fontSize = 13.sp, color = sub)
        GBlocks(intro)
        secs.forEachIndexed { i, t -> TopicCard(i + 1, t.title) { sec = i } }
        Row { OutlinedButton(onClick = { idx = -1 }) { Text("← All parts") }; nextPart() }
    } else {
        val t = secs[sec]
        Text("$partLine · Topic ${sec + 1} of ${secs.size}", fontSize = 13.sp, color = sub)
        Text(t.title, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.padding(top = 6.dp))
        GBlocks(t.blocks)
        if (g.credit.isNotBlank()) Text(g.credit + ".", fontSize = 13.sp, color = sub)
        Row {
            OutlinedButton(onClick = { sec = -1 }) { Text("← All topics") }
            if (sec + 1 < secs.size) Button(onClick = { sec += 1 }, modifier = Modifier.padding(start = 8.dp)) { Text("Next topic →") } else nextPart()
        }
    }
}

@Composable
private fun GTable(b: GBlock.Table) {
                val cols = b.rows.maxOfOrNull { it.size } ?: 0
                val w = if (cols <= 3) 170.dp else if (cols <= 5) 140.dp else 115.dp
                Column(Modifier.horizontalScroll(rememberScrollState()).border(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    b.rows.forEachIndexed { r, row ->
                        Row((if (r == 0) Modifier.background(Navy) else Modifier).height(IntrinsicSize.Min)) {
                            (0 until cols).forEach { k ->
                                val txt = row.getOrElse(k) { "" }
                                Text(if (r == 0) AnnotatedString(txt.replace("**", "")) else bold(txt),
                                    color = if (r == 0) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (r == 0) FontWeight.Bold else null, fontSize = 15.sp,
                                    modifier = Modifier.width(w).fillMaxHeight().border(0.5.dp, MaterialTheme.colorScheme.outlineVariant).padding(8.dp))
                            }
                        }
                    }
                }
            }
