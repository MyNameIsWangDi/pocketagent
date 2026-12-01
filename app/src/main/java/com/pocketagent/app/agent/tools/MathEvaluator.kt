package com.pocketagent.app.agent.tools

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic recursive-descent mathematical expression evaluator.
 */
object MathEvaluator {

    fun evaluate(expression: String): Double {
        val parser = Parser(expression)
        val result = parser.parseExpression()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("无法解析的字符: '${parser.peek()}'")
        }
        return result
    }

    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        val asLong = value.toLong()
        return if (value == asLong.toDouble()) {
            asLong.toString()
        } else {
            String.format(java.util.Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length
        fun peek(): Char = input[pos]

        fun skipWhitespace() {
            while (!isAtEnd() && input[pos].isWhitespace()) pos++
        }

        private fun eat(ch: Char): Boolean {
            skipWhitespace()
            if (!isAtEnd() && input[pos] == ch) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+') -> x += parseTerm()
                    eat('-') -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                when {
                    eat('*') -> x *= parsePower()
                    eat('/') -> {
                        val d = parsePower()
                        if (d == 0.0) throw IllegalArgumentException("除数不能为 0")
                        x /= d
                    }
                    eat('%') -> {
                        val d = parsePower()
                        if (d == 0.0) throw IllegalArgumentException("取余除数不能为 0")
                        x %= d
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (eat('^')) base.pow(parsePower()) else base
        }

        private fun parseUnary(): Double {
            if (eat('+')) return parseUnary()
            if (eat('-')) return -parseUnary()
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            skipWhitespace()
            if (eat('(')) {
                val x = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("缺少右括号 ')'")
                return x
            }
            if (!isAtEnd() && (input[pos].isDigit() || input[pos] == '.')) {
                val start = pos
                while (!isAtEnd() && (input[pos].isDigit() || input[pos] == '.')) pos++
                return input.substring(start, pos).toDoubleOrNull()
                    ?: throw IllegalArgumentException("无效数字: ${input.substring(start, pos)}")
            }
            if (!isAtEnd() && input[pos].isLetter()) {
                val start = pos
                while (!isAtEnd() && (input[pos].isLetterOrDigit() || input[pos] == '_')) pos++
                val name = input.substring(start, pos).lowercase()
                if (name == "pi") return PI
                if (name == "e") return kotlin.math.E
                if (!eat('(')) throw IllegalArgumentException("未知标识符: $name")
                val arg = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("函数 $name 缺少右括号 ')'")
                return when (name) {
                    "sqrt" -> sqrt(arg)
                    "abs" -> abs(arg)
                    "sin" -> sin(arg)
                    "cos" -> cos(arg)
                    "ln" -> ln(arg)
                    "round" -> round(arg)
                    else -> throw IllegalArgumentException("不支持的函数: $name")
                }
            }
            throw IllegalArgumentException("表达式语法错误")
        }
    }
}
