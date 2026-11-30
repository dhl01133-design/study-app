package kr.dhl.studyapp.wake

import kotlin.random.Random

/** One "find f′(k)" question; answers are always positive integers so the number pad is enough. */
data class Problem(val f: String, val at: String, val answer: Int, val df: String = "")

object Problems {
    fun next(r: Random = Random.Default): Problem = when (r.nextInt(8)) {
        0 -> {  // ax² + bx + c
            val a = r.int(1, 5); val b = r.int(1, 9); val c = r.int(0, 9); val k = r.int(1, 3)
            Problem(poly(a to 2, b to 1, c to 0), "f′($k)", 2 * a * k + b, poly(2 * a to 1, b to 0))
        }
        1 -> {  // ax³ + bx
            val a = r.int(1, 3); val b = r.int(1, 9); val k = r.int(1, 2)
            Problem(poly(a to 3, b to 1), "f′($k)", 3 * a * k * k + b, poly(3 * a to 2, b to 0))
        }
        2 -> {  // a sin bx at 0
            val a = r.int(1, 5); val b = r.int(2, 4)
            Problem((coef(a) + " sin ${b}x").trim(), "f′(0)", a * b, "${a * b} cos ${b}x")
        }
        3 -> {  // a e^(bx) at 0
            val a = r.int(1, 5); val b = r.int(2, 4)
            Problem(coef(a) + "e" + sup(b) + "ˣ", "f′(0)", a * b, "${a * b}e" + sup(b) + "ˣ")
        }
        4 -> {  // (x + a)(x + b)
            val a = r.int(1, 6); val b = r.int(1, 6); val k = r.int(1, 3)
            Problem("(x + $a)(x + $b)", "f′($k)", 2 * k + a + b, "2x + ${a + b}")
        }
        5 -> {  // a ln x at k, a divisible by k
            val k = r.int(1, 3); val m = r.int(1, 5)
            Problem((coef(k * m) + " ln x").trim(), "f′($k)", m, "${k * m}/x")
        }
        6 -> {  // xⁿ at 2
            val n = r.int(2, 4)
            Problem("x" + sup(n), "f′(2)", n shl (n - 1), poly(n to n - 1))
        }
        else -> {  // (ax + b)² at 0
            val a = r.int(1, 4); val b = r.int(1, 5)
            Problem("(${coef(a)}x + $b)²", "f′(0)", 2 * a * b, "${2 * a}(${coef(a)}x + $b)")
        }
    }.let { it.copy(f = "f(x) = " + it.f, df = "f′(x) = " + it.df) }

    private fun Random.int(from: Int, to: Int) = nextInt(from, to + 1)

    private fun coef(a: Int) = if (a == 1) "" else a.toString()

    private fun sup(n: Int) = n.toString().map { "⁰¹²³⁴⁵⁶⁷⁸⁹"[it - '0'] }.joinToString("")

    /** Terms (coefficient to power), zero coefficients dropped: 3x² + x + 4. */
    private fun poly(vararg terms: Pair<Int, Int>) = terms.filter { it.first != 0 }.joinToString(" + ") { (a, n) ->
        when (n) {
            0 -> a.toString()
            1 -> coef(a) + "x"
            else -> coef(a) + "x" + sup(n)
        }
    }
}
