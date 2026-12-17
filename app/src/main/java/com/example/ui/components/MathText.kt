package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

sealed interface LatexSegment {
    data class Plain(val text: String) : LatexSegment
    data class InlineMath(val latex: String) : LatexSegment
    data class DisplayMath(val latex: String) : LatexSegment
}

sealed interface LatexNode {
    data class RowNode(val children: List<LatexNode>) : LatexNode
    data class TextNode(
        val text: String,
        val isItalic: Boolean = false,
        val isBold: Boolean = false
    ) : LatexNode
    data class SupSubNode(
        val base: LatexNode?,
        val sup: LatexNode?,
        val sub: LatexNode?
    ) : LatexNode
    data class FractionNode(
        val numerator: LatexNode,
        val denominator: LatexNode
    ) : LatexNode
    data class SqrtNode(
        val index: LatexNode?,
        val radicand: LatexNode
    ) : LatexNode
    data class DecorationNode(
        val accent: String,
        val body: LatexNode
    ) : LatexNode
}

object LatexEngine {

    private val SYMBOL_MAP = mapOf(
        // Greek lowercase
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "varrho" to "ϱ",
        "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
        "phi" to "φ", "varphi" to "ϕ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
        // Greek uppercase
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        // Operators & Physics relations
        "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±", "mp" to "∓",
        "ast" to "∗", "star" to "⋆", "circ" to "°", "degree" to "°",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "sim" to "~", "simeq" to "≃", "cong" to "≅", "propto" to "∝",
        "ll" to "≪", "gg" to "≫",
        // Calculus, Sum & Arrows
        "sum" to "∑", "prod" to "∏", "int" to "∫", "iint" to "∬", "oint" to "∮",
        "partial" to "∂", "nabla" to "∇", "infty" to "∞",
        "rightarrow" to "→", "to" to "→", "leftarrow" to "←", "leftrightarrow" to "↔",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "iff" to "⇔",
        "implies" to "⇒", "uparrow" to "↑", "downarrow" to "↓",
        // Geometry & Logic
        "angle" to "∠", "perp" to "⊥", "parallel" to "∥", "triangle" to "△",
        "forall" to "∀", "exists" to "∃", "in" to "∈", "notin" to "∉",
        "subset" to "⊂", "subseteq" to "⊆", "cup" to "∪", "cap" to "∩",
        "emptyset" to "∅", "therefore" to "∴", "because" to "∵",
        "dots" to "…", "ldots" to "…", "cdots" to "⋯",
        // Units / Special
        "hbar" to "ℏ", "ell" to "ℓ", "Re" to "ℜ", "Im" to "ℑ", "AA" to "Å",
        // Spacing & escaped punctuation
        "," to " ", ";" to " ", ":" to " ", "!" to "", "quad" to "  ", "qquad" to "    ",
        "%" to "%", "&" to "&", "#" to "#", "$" to "$", "_" to "_", "{" to "{", "}" to "}"
    )

    private val FUNCTION_NAMES = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc",
        "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "log", "ln", "lg", "exp", "lim", "max", "min", "sup", "inf", "det", "mod"
    )

    private val TEXT_COMMANDS = setOf("text", "mathrm", "textbf", "mathbf", "mathit", "mathsf", "operatorname", "unit")

    fun containsLatexSyntax(raw: String): Boolean {
        if (raw.isBlank()) return false
        return raw.contains('$') ||
            raw.contains("\\(") ||
            raw.contains("\\[") ||
            raw.contains("\\frac") ||
            raw.contains("\\dfrac") ||
            raw.contains("\\tfrac") ||
            raw.contains("\\sqrt") ||
            Regex("""\\[a-zA-Z]{2,}""").containsMatchIn(raw)
    }

    fun splitSegments(raw: String, treatUnwrappedLatexAsMath: Boolean = false): List<LatexSegment> {
        if (raw.isEmpty()) return emptyList()
        val hasExplicitDelimiters = raw.contains('$') || raw.contains("\\(") || raw.contains("\\[")
        if (!hasExplicitDelimiters) {
            if (treatUnwrappedLatexAsMath && (raw.contains('\\') || raw.contains('^') || raw.contains('_'))) {
                return listOf(LatexSegment.DisplayMath(raw.trim()))
            }
            return listOf(LatexSegment.Plain(raw))
        }

        val segments = mutableListOf<LatexSegment>()
        val plainBuf = StringBuilder()
        var i = 0
        val n = raw.length

        fun flushPlain() {
            if (plainBuf.isNotEmpty()) {
                segments.add(LatexSegment.Plain(plainBuf.toString()))
                plainBuf.clear()
            }
        }

        while (i < n) {
            // Escaped dollar \$
            if (raw[i] == '\\' && i + 1 < n && raw[i + 1] == '$') {
                plainBuf.append('$')
                i += 2
                continue
            }
            // Display math $$...$$
            if (i + 1 < n && raw[i] == '$' && raw[i + 1] == '$') {
                val close = findClosingDollar(raw, i + 2, doubleDollar = true)
                if (close != -1) {
                    flushPlain()
                    val math = raw.substring(i + 2, close).trim()
                    if (math.isNotEmpty()) segments.add(LatexSegment.DisplayMath(math))
                    i = close + 2
                    continue
                }
            }
            // Display math \[...\]
            if (i + 1 < n && raw[i] == '\\' && raw[i + 1] == '[') {
                val close = raw.indexOf("\\]", startIndex = i + 2)
                if (close != -1) {
                    flushPlain()
                    val math = raw.substring(i + 2, close).trim()
                    if (math.isNotEmpty()) segments.add(LatexSegment.DisplayMath(math))
                    i = close + 2
                    continue
                }
            }
            // Inline math \(...\)
            if (i + 1 < n && raw[i] == '\\' && raw[i + 1] == '(') {
                val close = raw.indexOf("\\)", startIndex = i + 2)
                if (close != -1) {
                    flushPlain()
                    val math = raw.substring(i + 2, close).trim()
                    if (math.isNotEmpty()) segments.add(LatexSegment.InlineMath(math))
                    i = close + 2
                    continue
                }
            }
            // Inline math $...$
            if (raw[i] == '$') {
                val close = findClosingDollar(raw, i + 1, doubleDollar = false)
                if (close != -1) {
                    flushPlain()
                    val math = raw.substring(i + 1, close).trim()
                    if (math.isNotEmpty()) segments.add(LatexSegment.InlineMath(math))
                    i = close + 1
                    continue
                }
            }

            plainBuf.append(raw[i])
            i++
        }
        flushPlain()
        return segments
    }

    private fun findClosingDollar(text: String, start: Int, doubleDollar: Boolean): Int {
        var i = start
        while (i < text.length) {
            if (text[i] == '\\' && i + 1 < text.length && text[i + 1] == '$') {
                i += 2
                continue
            }
            if (doubleDollar) {
                if (i + 1 < text.length && text[i] == '$' && text[i + 1] == '$') return i
            } else {
                if (text[i] == '\n') return -1
                if (text[i] == '$') return i
            }
            i++
        }
        return -1
    }

    fun parseLatex(latex: String): LatexNode = Parser(latex).parseExpression()

    fun toReadableString(node: LatexNode): String = when (node) {
        is LatexNode.TextNode -> node.text
        is LatexNode.RowNode -> node.children.joinToString("") { toReadableString(it) }
        is LatexNode.FractionNode -> "(${toReadableString(node.numerator)})/(${toReadableString(node.denominator)})"
        is LatexNode.SqrtNode -> {
            val prefix = node.index?.let { "^${toReadableString(it)}" }.orEmpty()
            "${prefix}√(${toReadableString(node.radicand)})"
        }
        is LatexNode.DecorationNode -> "${toReadableString(node.body)}${node.accent}"
        is LatexNode.SupSubNode -> buildString {
            node.base?.let { append(toReadableString(it)) }
            node.sub?.let { append("_${toReadableString(it)}") }
            node.sup?.let { append("^${toReadableString(it)}") }
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseExpression(stopChar: Char? = null, depth: Int = 0): LatexNode {
            if (depth > 16) {
                val sb = StringBuilder()
                while (pos < src.length) {
                    val ch = src[pos++]
                    if (stopChar != null && ch == stopChar) break
                    sb.append(ch)
                }
                return LatexNode.TextNode(sb.toString(), isItalic = false)
            }
            val nodes = mutableListOf<LatexNode>()
            while (pos < src.length) {
                val ch = src[pos]
                if (stopChar != null && ch == stopChar) {
                    pos++
                    break
                }
                if (ch.isWhitespace()) {
                    pos++
                    if (nodes.lastOrNull()?.let { it is LatexNode.TextNode && it.text.endsWith(" ") } == false) {
                        nodes.add(LatexNode.TextNode(" ", isItalic = false))
                    }
                    continue
                }
                if (ch == '^' || ch == '_') {
                    val base = if (nodes.isNotEmpty() && !(nodes.last() is LatexNode.TextNode && (nodes.last() as LatexNode.TextNode).text == " ")) {
                        nodes.removeAt(nodes.lastIndex)
                    } else null
                    var sup: LatexNode? = null
                    var sub: LatexNode? = null
                    while (pos < src.length && (src[pos] == '^' || src[pos] == '_')) {
                        val isSup = src[pos] == '^'
                        pos++
                        skipWhitespace()
                        val arg = parseAtomOrGroup(depth + 1)
                        if (isSup) sup = arg else sub = arg
                    }
                    nodes.add(LatexNode.SupSubNode(base, sup, sub))
                    continue
                }
                nodes.add(parseAtomOrGroup(depth + 1))
            }
            return if (nodes.size == 1) nodes[0] else LatexNode.RowNode(nodes)
        }

        private fun parseAtomOrGroup(depth: Int): LatexNode {
            if (pos >= src.length) return LatexNode.TextNode("")
            skipWhitespace()
            if (pos >= src.length) return LatexNode.TextNode("")
            if (depth > 16) {
                val ch = src[pos++]
                return LatexNode.TextNode(ch.toString(), isItalic = false)
            }
            return when (val ch = src[pos]) {
                '{' -> {
                    pos++
                    val inner = parseExpression(stopChar = '}', depth = depth + 1)
                    // Handle Indonesian KaTeX decimal comma `{,}` cleanly
                    if (inner is LatexNode.TextNode && inner.text == ",") {
                        LatexNode.TextNode(",", isItalic = false)
                    } else {
                        inner
                    }
                }
                '\\' -> parseCommand(depth + 1)
                else -> {
                    pos++
                    val isLetter = ch in 'a'..'z' || ch in 'A'..'Z'
                    LatexNode.TextNode(ch.toString(), isItalic = isLetter)
                }
            }
        }

        private fun parseCommand(depth: Int): LatexNode {
            pos++ // skip '\'
            if (pos >= src.length) return LatexNode.TextNode("")
            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                if (first == '\\') return LatexNode.TextNode("\n", isItalic = false)
                val mapped = SYMBOL_MAP[first.toString()] ?: first.toString()
                return LatexNode.TextNode(mapped, isItalic = false)
            }
            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val cmd = src.substring(start, pos)

            // Skip \left and \right wrapper keywords
            if (cmd == "left" || cmd == "right" || cmd == "big" || cmd == "Big" || cmd == "displaystyle") {
                skipWhitespace()
                if ((cmd == "left" || cmd == "right") && pos < src.length && src[pos] == '.') {
                    pos++
                    return LatexNode.TextNode("")
                }
                return LatexNode.TextNode("")
            }

            if (cmd == "frac" || cmd == "dfrac" || cmd == "tfrac") {
                val num = parseAtomOrGroup(depth + 1)
                val den = parseAtomOrGroup(depth + 1)
                return LatexNode.FractionNode(num, den)
            }

            if (cmd == "sqrt") {
                skipWhitespace()
                var indexNode: LatexNode? = null
                if (pos < src.length && src[pos] == '[') {
                    pos++
                    indexNode = parseExpression(stopChar = ']', depth = depth + 1)
                }
                val radicand = parseAtomOrGroup(depth + 1)
                return LatexNode.SqrtNode(indexNode, radicand)
            }

            if (cmd in TEXT_COMMANDS) {
                val inner = parseAtomOrGroup(depth + 1)
                val plain = toReadableString(inner)
                return LatexNode.TextNode(
                    text = plain,
                    isItalic = cmd == "mathit",
                    isBold = cmd == "textbf" || cmd == "mathbf"
                )
            }

            if (cmd == "vec") return LatexNode.DecorationNode("\u20D7", parseAtomOrGroup(depth + 1))
            if (cmd == "bar" || cmd == "overline") return LatexNode.DecorationNode("\u0304", parseAtomOrGroup(depth + 1))
            if (cmd == "hat") return LatexNode.DecorationNode("\u0302", parseAtomOrGroup(depth + 1))
            if (cmd == "dot") return LatexNode.DecorationNode("\u0307", parseAtomOrGroup(depth + 1))

            if (cmd in FUNCTION_NAMES) {
                return LatexNode.TextNode(cmd, isItalic = false)
            }

            SYMBOL_MAP[cmd]?.let { symbol ->
                return LatexNode.TextNode(symbol, isItalic = false)
            }

            return LatexNode.TextNode(cmd, isItalic = false)
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}

private sealed interface RenderParagraphItem {
    data class TextLine(val parts: List<LatexSegment>) : RenderParagraphItem
    data class DisplayBlock(val latex: String) : RenderParagraphItem
}

@Composable
fun MathText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    forceMathBlock: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val segments = remember(text, forceMathBlock) {
        LatexEngine.splitSegments(text, treatUnwrappedLatexAsMath = forceMathBlock)
    }

    if (segments.isEmpty()) {
        Text(text = text, style = style, color = color, modifier = modifier, maxLines = maxLines, overflow = overflow)
        return
    }

    // Fast path for pure plain text without math
    if (segments.size == 1 && segments[0] is LatexSegment.Plain) {
        Text(
            text = (segments[0] as LatexSegment.Plain).text,
            style = style,
            color = color,
            modifier = modifier,
            maxLines = maxLines,
            overflow = overflow
        )
        return
    }

    val resolvedColor = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> MaterialTheme.colorScheme.onSurface
    }

    val items = remember(segments) {
        val out = mutableListOf<RenderParagraphItem>()
        val inlineBuf = mutableListOf<LatexSegment>()
        for (seg in segments) {
            if (seg is LatexSegment.DisplayMath) {
                if (inlineBuf.isNotEmpty()) {
                    out.add(RenderParagraphItem.TextLine(inlineBuf.toList()))
                    inlineBuf.clear()
                }
                out.add(RenderParagraphItem.DisplayBlock(seg.latex))
            } else {
                inlineBuf.add(seg)
            }
        }
        if (inlineBuf.isNotEmpty()) {
            out.add(RenderParagraphItem.TextLine(inlineBuf.toList()))
        }
        out
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            when (item) {
                is RenderParagraphItem.TextLine -> {
                    InlineMathParagraph(
                        parts = item.parts,
                        style = style,
                        color = resolvedColor,
                        maxLines = maxLines,
                        overflow = overflow
                    )
                }
                is RenderParagraphItem.DisplayBlock -> {
                    LatexDisplayFormulaBox(
                        latex = item.latex,
                        style = style,
                        color = resolvedColor,
                        showContainer = !forceMathBlock
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineMathParagraph(
    parts: List<LatexSegment>,
    style: TextStyle,
    color: Color,
    maxLines: Int,
    overflow: TextOverflow
) {
    val inlineContents = remember { mutableMapOf<String, InlineTextContent>() }
    val annotated = remember(parts, style, color) {
        inlineContents.clear()
        var fracCounter = 0
        buildAnnotatedString {
            parts.forEach { part ->
                when (part) {
                    is LatexSegment.Plain -> append(part.text)
                    is LatexSegment.InlineMath -> {
                        val ast = LatexEngine.parseLatex(part.latex)
                        appendNodeToAnnotatedString(
                            node = ast,
                            inlineContents = inlineContents,
                            nextId = { "frac_${fracCounter++}" },
                            style = style,
                            color = color
                        )
                    }
                    is LatexSegment.DisplayMath -> Unit
                }
            }
        }
    }

    Text(
        text = annotated,
        inlineContent = inlineContents,
        style = style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow
    )
}

private fun AnnotatedString.Builder.appendNodeToAnnotatedString(
    node: LatexNode,
    inlineContents: MutableMap<String, InlineTextContent>,
    nextId: () -> String,
    style: TextStyle,
    color: Color
) {
    when (node) {
        is LatexNode.TextNode -> {
            val span = SpanStyle(
                fontStyle = if (node.isItalic) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (node.isBold) FontWeight.Bold else (style.fontWeight ?: FontWeight.Normal),
                fontFamily = FontFamily.Serif
            )
            pushStyle(span)
            append(node.text)
            pop()
        }
        is LatexNode.RowNode -> {
            node.children.forEach { appendNodeToAnnotatedString(it, inlineContents, nextId, style, color) }
        }
        is LatexNode.DecorationNode -> {
            val baseStr = LatexEngine.toReadableString(node.body)
            pushStyle(SpanStyle(fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif))
            append(baseStr)
            append(node.accent)
            pop()
        }
        is LatexNode.SupSubNode -> {
            node.base?.let { appendNodeToAnnotatedString(it, inlineContents, nextId, style, color) }
            node.sub?.let { subNode ->
                val subSize = if (style.fontSize.isSp) (style.fontSize.value * 0.72f).sp else 11.sp
                pushStyle(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = subSize, fontFamily = FontFamily.Serif))
                append(LatexEngine.toReadableString(subNode))
                pop()
            }
            node.sup?.let { supNode ->
                val supSize = if (style.fontSize.isSp) (style.fontSize.value * 0.72f).sp else 11.sp
                pushStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = supSize, fontFamily = FontFamily.Serif))
                append(LatexEngine.toReadableString(supNode))
                pop()
            }
        }
        is LatexNode.SqrtNode -> {
            node.index?.let { idxNode ->
                val supSize = if (style.fontSize.isSp) (style.fontSize.value * 0.68f).sp else 10.sp
                pushStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = supSize))
                append(LatexEngine.toReadableString(idxNode))
                pop()
            }
            append("√(")
            appendNodeToAnnotatedString(node.radicand, inlineContents, nextId, style, color)
            append(")")
        }
        is LatexNode.FractionNode -> {
            val numStr = LatexEngine.toReadableString(node.numerator).trim()
            val denStr = LatexEngine.toReadableString(node.denominator).trim()
            val maxChars = maxOf(numStr.length, denStr.length)
            if (maxChars <= 16 && !hasNestedFraction(node.numerator) && !hasNestedFraction(node.denominator)) {
                val id = nextId()
                val widthEm = (maxChars.coerceAtLeast(1) * 0.62f + 0.75f).em
                inlineContents[id] = InlineTextContent(
                    placeholder = Placeholder(
                        width = widthEm,
                        height = 2.25.em,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                    )
                ) {
                    val fracSize = if (style.fontSize.isSp) (style.fontSize.value * 0.72f).sp else 11.sp
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = buildFlatAnnotated(node.numerator, style.copy(fontSize = fracSize)),
                            fontSize = fracSize,
                            lineHeight = fracSize * 1.1f,
                            color = color,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(color.copy(alpha = 0.85f))
                        )
                        Text(
                            text = buildFlatAnnotated(node.denominator, style.copy(fontSize = fracSize)),
                            fontSize = fracSize,
                            lineHeight = fracSize * 1.1f,
                            color = color,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                appendInlineContent(id, "$numStr/$denStr")
            } else {
                append("(")
                appendNodeToAnnotatedString(node.numerator, inlineContents, nextId, style, color)
                append(") / (")
                appendNodeToAnnotatedString(node.denominator, inlineContents, nextId, style, color)
                append(")")
            }
        }
    }
}

private fun buildFlatAnnotated(node: LatexNode, style: TextStyle): AnnotatedString {
    val dummy = mutableMapOf<String, InlineTextContent>()
    var idx = 0
    return buildAnnotatedString {
        appendNodeToAnnotatedString(node, dummy, { "f_${idx++}" }, style, Color.Unspecified)
    }
}

private fun hasNestedFraction(node: LatexNode): Boolean = when (node) {
    is LatexNode.FractionNode -> true
    is LatexNode.RowNode -> node.children.any { hasNestedFraction(it) }
    is LatexNode.SupSubNode -> (node.base?.let { hasNestedFraction(it) } == true) ||
        (node.sup?.let { hasNestedFraction(it) } == true) ||
        (node.sub?.let { hasNestedFraction(it) } == true)
    is LatexNode.SqrtNode -> hasNestedFraction(node.radicand)
    is LatexNode.DecorationNode -> hasNestedFraction(node.body)
    is LatexNode.TextNode -> false
}

@Composable
fun LatexDisplayFormulaBox(
    latex: String,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    showContainer: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ast = remember(latex) { LatexEngine.parseLatex(latex) }
    val inner: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            LatexAstView(node = ast, style = style, color = color)
        }
    }

    if (showContainer) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = MaterialTheme.shapes.small,
            modifier = modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                inner()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            inner()
        }
    }
}

@Composable
private fun LatexAstView(
    node: LatexNode,
    style: TextStyle,
    color: Color
) {
    when (node) {
        is LatexNode.TextNode -> {
            Text(
                text = node.text,
                style = style.copy(
                    color = color,
                    fontFamily = FontFamily.Serif,
                    fontStyle = if (node.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (node.isBold) FontWeight.Bold else (style.fontWeight ?: FontWeight.Medium)
                )
            )
        }
        is LatexNode.RowNode -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                node.children.forEach { child ->
                    LatexAstView(node = child, style = style, color = color)
                }
            }
        }
        is LatexNode.DecorationNode -> {
            Text(
                text = "${LatexEngine.toReadableString(node.body)}${node.accent}",
                style = style.copy(color = color, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)
            )
        }
        is LatexNode.FractionNode -> {
            val childSize = if (style.fontSize.isSp) (style.fontSize.value * 0.84f).sp else 13.sp
            val childStyle = style.copy(fontSize = childSize, lineHeight = childSize * 1.15f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                LatexAstView(node = node.numerator, style = childStyle, color = color)
                Box(
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .widthIn(min = 24.dp)
                        .height(1.5.dp)
                        .background(color.copy(alpha = 0.85f))
                )
                LatexAstView(node = node.denominator, style = childStyle, color = color)
            }
        }
        is LatexNode.SqrtNode -> {
            val indexSize = if (style.fontSize.isSp) (style.fontSize.value * 0.68f).sp else 10.sp
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                node.index?.let { idx ->
                    Box(modifier = Modifier.offset(y = (-6).dp)) {
                        LatexAstView(node = idx, style = style.copy(fontSize = indexSize), color = color)
                    }
                }
                Text(
                    text = "√",
                    style = style.copy(color = color, fontSize = if (style.fontSize.isSp) (style.fontSize.value * 1.15f).sp else 18.sp)
                )
                Column(modifier = Modifier.padding(top = 2.dp)) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 18.dp)
                            .height(1.4.dp)
                            .background(color.copy(alpha = 0.85f))
                    )
                    Box(modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)) {
                        LatexAstView(node = node.radicand, style = style, color = color)
                    }
                }
            }
        }
        is LatexNode.SupSubNode -> {
            val scriptSize = if (style.fontSize.isSp) (style.fontSize.value * 0.72f).sp else 11.sp
            val scriptStyle = style.copy(fontSize = scriptSize, lineHeight = scriptSize * 1.1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                node.base?.let { LatexAstView(node = it, style = style, color = color) }
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    node.sup?.let {
                        Box(modifier = Modifier.offset(y = (-4).dp)) {
                            LatexAstView(node = it, style = scriptStyle, color = color)
                        }
                    }
                    node.sub?.let {
                        Box(modifier = Modifier.offset(y = 3.dp)) {
                            LatexAstView(node = it, style = scriptStyle, color = color)
                        }
                    }
                }
            }
        }
    }
}
