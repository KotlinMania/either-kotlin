// port-lint: tests lib.rs
package io.github.kotlinmania.either

import io.github.kotlinmania.serde.SerdeResult
import io.github.kotlinmania.serdecore.de.Deserialize
import io.github.kotlinmania.serdecore.de.Deserializer
import io.github.kotlinmania.serdecore.de.I32Deserialize
import io.github.kotlinmania.serdecore.de.StringDeserialize
import io.github.kotlinmania.serdecore.ser.Serialize
import io.github.kotlinmania.serdecore.ser.Serializer
import io.github.kotlinmania.serdejson.fromStr
import io.github.kotlinmania.serdejson.toStr
import io.github.kotlinmania.serdetest.Token
import io.github.kotlinmania.serdetest.assertDeTokens
import io.github.kotlinmania.serdetest.assertTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.kotlinmania.either.serdeuntagged.deserialize as decodeUntagged
import io.github.kotlinmania.either.serdeuntagged.serialize as encodeUntagged
import io.github.kotlinmania.either.serdeuntaggedoptional.deserialize as decodeOptional
import io.github.kotlinmania.either.serdeuntaggedoptional.serialize as encodeOptional

class EitherTest {
    @Test
    fun basic() {
        var e: Either<Int, Int> = Either.Left(2)
        val r: Either<Int, Int> = Either.Right(2)
        assertEquals(Either.Left(2), e)
        e = r
        assertEquals(Either.Right(2), e)
        assertNull(e.left())
        assertEquals(2, e.right())
        assertEquals(2, e.asRef<Int, Int, Any>().right())
    }

    @Test
    fun macros() {
        fun a(): Either<Int, Int> {
            val eitherVal: Either<Int, Int> = Either.Right(1337)
            val x =
                when (eitherVal) {
                    is Either.Left -> return Either.Left(eitherVal.value * 2)
                    is Either.Right -> eitherVal.value
                }
            return Either.Right(x)
        }
        assertEquals(Either.Right(1337), a())

        fun b(): Either<String, String> {
            val eitherVal: Either<String, String> = Either.Left("foo bar")
            val x =
                when (eitherVal) {
                    is Either.Left -> eitherVal.value
                    is Either.Right -> return Either.Right(eitherVal.value)
                }
            return Either.Left(x)
        }
        assertEquals(Either.Left("foo bar"), b())
    }

    @Test
    fun deref() {
        fun isStr(s: CharSequence) {
            assertTrue(s.isNotEmpty())
        }
        val value: Either<String, String> = Either.Left("test")
        when (value) {
            is Either.Left -> isStr(value.value)
            is Either.Right -> isStr(value.value)
        }
    }

    @Test
    fun iter() {
        val x = 3
        val iter: Iterator<Int> =
            when (x) {
                3 -> (0 until 10).iterator()
                else -> (17 until 100).iterator()
            }
        val eitherIter: Either<Iterator<Int>, Iterator<Int>> = Either.Left(iter)
        val intoIter = eitherIter.intoIter()

        assertEquals(0, intoIter.next())
        var count = 0
        while (intoIter.hasNext()) {
            intoIter.next()
            count++
        }
        assertEquals(9, count)
    }

    @Test
    fun isLeftAndIsRight() {
        val left: Either<Int, String> = Either.Left(1)
        val right: Either<Int, String> = Either.Right("hello")
        assertTrue(left.isLeft())
        assertFalse(left.isRight())
        assertTrue(right.isRight())
        assertFalse(right.isLeft())
    }

    @Test
    fun isLeftAnd() {
        val left: Either<Int, Int> = Either.Left(2)
        val left0: Either<Int, Int> = Either.Left(0)
        val right: Either<Int, Int> = Either.Right(2)
        assertTrue(left.isLeftAnd { it > 1 })
        assertFalse(left0.isLeftAnd { it > 1 })
        assertFalse(right.isLeftAnd { it > 1 })
    }

    @Test
    fun isRightAnd() {
        val right: Either<Int, Int> = Either.Right(2)
        val right0: Either<Int, Int> = Either.Right(0)
        val left: Either<Int, Int> = Either.Left(2)
        assertTrue(right.isRightAnd { it > 1 })
        assertFalse(right0.isRightAnd { it > 1 })
        assertFalse(left.isRightAnd { it > 1 })
    }

    @Test
    fun leftAndRight() {
        val left: Either<String, Int> = Either.Left("value")
        val right: Either<String, Int> = Either.Right(321)
        assertEquals("value", left.left())
        assertNull(left.right())
        assertNull(right.left())
        assertEquals(321, right.right())
    }

    @Test
    fun flip() {
        val left: Either<String, Int> = Either.Left("hello")
        val right: Either<String, Int> = Either.Right(42)
        assertEquals(Either.Right("hello"), left.flip())
        assertEquals(Either.Left(42), right.flip())
    }

    @Test
    fun mapLeft() {
        val left: Either<Int, String> = Either.Left(123)
        val right: Either<Int, String> = Either.Right("hello")
        assertEquals(Either.Left(246), left.mapLeft { it * 2 })
        assertEquals(Either.Right("hello"), right.mapLeft { it * 2 })
    }

    @Test
    fun mapRight() {
        val left: Either<Int, String> = Either.Left(123)
        val right: Either<Int, String> = Either.Right("hello")
        assertEquals(Either.Left(123), left.mapRight { it.uppercase() })
        assertEquals(Either.Right("HELLO"), right.mapRight { it.uppercase() })
    }

    @Test
    fun mapEither() {
        val left: Either<String, Int> = Either.Left("hello")
        val right: Either<String, Int> = Either.Right(42)
        assertEquals(Either.Left(5), left.mapEither({ it.length }, { it.toString() }))
        assertEquals(Either.Right("42"), right.mapEither({ it.length }, { it.toString() }))
    }

    @Test
    fun either() {
        val left: Either<Int, Int> = Either.Left(4)
        val right: Either<Int, Int> = Either.Right(-4)
        assertEquals(16, left.either({ it * it }, { -it }))
        assertEquals(4, right.either({ it * it }, { -it }))
    }

    @Test
    fun leftAnd() {
        val left: Either<Int, Int> = Either.Left(123)
        val right: Either<Int, Int> = Either.Right(123)
        assertEquals(Either.Right(246), left.leftAnd(Either.Right(246)))
        assertEquals(Either.Right(123), right.leftAnd(Either.Right(246)))
        assertEquals(Either.Right(123), right.leftAnd(Either.Left(246)))
    }

    @Test
    fun rightAnd() {
        val left: Either<Int, Int> = Either.Left(123)
        val right: Either<Int, Int> = Either.Right(123)
        assertEquals(Either.Left(123), left.rightAnd(Either.Right(246)))
        assertEquals(Either.Right(246), right.rightAnd(Either.Right(246)))
        assertEquals(Either.Left(246), right.rightAnd(Either.Left(246)))
    }

    @Test
    fun leftAndThen() {
        val left: Either<Int, String> = Either.Left(3)
        val right: Either<Int, String> = Either.Right("hello")
        assertEquals(Either.Right("3"), left.leftAndThen { Either.Right(it.toString()) })
        assertEquals(Either.Right("hello"), right.leftAndThen { Either.Right(it.toString()) })
    }

    @Test
    fun rightAndThen() {
        val left: Either<Int, String> = Either.Left(123)
        val right: Either<Int, String> = Either.Right("hello")
        assertEquals(Either.Left(123), left.rightAndThen { Either.Left(it.length) })
        assertEquals(Either.Left(5), right.rightAndThen { Either.Left(it.length) })
    }

    @Test
    fun leftOrDefaultAndRightOrDefault() {
        val left: Either<String, Int> = Either.Left("hello")
        val right: Either<String, Int> = Either.Right(42)
        assertEquals("hello", left.leftOrDefault())
        assertEquals(42, right.rightOrDefault())
    }

    @Test
    fun leftOrElseAndRightOrElse() {
        val left: Either<String, Int> = Either.Left("3")
        val right: Either<String, Int> = Either.Right(3)
        assertEquals("3", left.leftOrElse { it.toString() })
        assertEquals("3", right.leftOrElse { it.toString() })
        assertEquals(3, right.rightOrElse { it.length })
    }

    @Test
    fun unwrapLeftAndExpectLeft() {
        val left: Either<Int, String> = Either.Left(3)
        assertEquals(3, left.unwrapLeft())
        assertEquals(3, left.expectLeft("should be left"))
    }

    @Test
    fun unwrapRightAndExpectRight() {
        val right: Either<String, Int> = Either.Right(3)
        assertEquals(3, right.unwrapRight())
        assertEquals(3, right.expectRight("should be right"))
    }

    @Test
    fun inspectLeftAndInspectRight() {
        val left: Either<Int, Int> = Either.Left(2)
        val right: Either<Int, Int> = Either.Right(2)
        var leftSeen = 0
        var rightSeen = 0
        val leftResult = left.inspectLeft { leftSeen = it }.leftOr(0)
        val rightResult = right.inspectRight { rightSeen = it }.leftOr(0)
        assertEquals(2, leftResult)
        assertEquals(2, leftSeen)
        assertEquals(0, rightResult)
        assertEquals(2, rightSeen)
    }

    @Test
    fun flipAndIntoInner() {
        val left: Either<Int, Int> = Either.Left(123)
        val right: Either<Int, Int> = Either.Right(123)
        assertEquals(123, left.flip().intoInner())
        assertEquals(123, right.flip().intoInner())
    }

    @Test
    fun factorNone() {
        val left: Either<String?, Int?> = Either.Left("value")
        val right: Either<String?, Int?> = Either.Right(42)
        val leftNone: Either<String?, Int?> = Either.Left(null)
        val rightNone: Either<String?, Int?> = Either.Right(null)
        assertEquals(Either.Left("value"), left.factorNone())
        assertEquals(Either.Right(42), right.factorNone())
        assertNull(leftNone.factorNone())
        assertNull(rightNone.factorNone())
    }

    @Test
    fun factorFirstAndFactorSecond() {
        val left: Either<Pair<Int, String>, Pair<Int, Int>> = Either.Left(Pair(123, "a"))
        val right: Either<Pair<Int, String>, Pair<Int, Int>> = Either.Right(Pair(456, 789))
        assertEquals(Pair(123, Either.Left("a")), left.factorFirst())
        assertEquals(Pair(456, Either.Right(789)), right.factorFirst())

        val leftS: Either<Pair<String, Int>, Pair<Int, Int>> = Either.Left(Pair("a", 123))
        val rightS: Either<Pair<String, Int>, Pair<Int, Int>> = Either.Right(Pair(789, 456))
        assertEquals(Pair(Either.Left("a"), 123), leftS.factorSecond())
        assertEquals(Pair(Either.Right(789), 456), rightS.factorSecond())
    }

    @Test
    fun error() {
        val failure: Result<String> = Result.failure(IllegalStateException("boom"))
        val either = from(failure)
        assertTrue(either.isLeft())
        assertEquals("boom", either.left()?.message)
    }

    @Test
    fun testEitherSerde() {
        val leftVal: Either<Int, String> = Either.Left(42)
        val leftTokens =
            listOf(
                Token.NewtypeVariant("Either", "Left"),
                Token.I32(42),
            )
        assertTokens(leftVal, EitherSerde.decoder(I32Deserialize, StringDeserialize), leftTokens)

        val rightVal: Either<Int, String> = Either.Right("hello")
        val rightTokens =
            listOf(
                Token.NewtypeVariant("Either", "Right"),
                Token.Str("hello"),
            )
        assertTokens(rightVal, EitherSerde.decoder(I32Deserialize, StringDeserialize), rightTokens)
    }

    @Test
    fun testEitherSerdeUntagged() {
        val leftVal: Either<Int, String> = Either.Left(42)
        assertDeTokens(leftVal, untaggedDecoder(I32Deserialize, StringDeserialize), listOf(Token.I32(42)))

        val rightVal: Either<Int, String> = Either.Right("hello")
        assertDeTokens(rightVal, untaggedDecoder(I32Deserialize, StringDeserialize), listOf(Token.Str("hello")))
    }

    @Test
    fun testEitherSerdeUntaggedOptional() {
        val leftVal: Either<Int, String>? = Either.Left(42)
        assertDeTokens(leftVal, optionalDecoder(I32Deserialize, StringDeserialize), listOf(Token.Some, Token.I32(42)))

        val rightVal: Either<Int, String>? = Either.Right("hello")
        assertDeTokens(rightVal, optionalDecoder(I32Deserialize, StringDeserialize), listOf(Token.Some, Token.Str("hello")))

        val nullVal: Either<Int, String>? = null
        assertDeTokens(nullVal, optionalDecoder(I32Deserialize, StringDeserialize), listOf(Token.None))
    }

    @Test
    fun serdeUntaggedTest() {
        val decoder = untaggedDecoder(I32Deserialize, StringDeserialize)
        val leftVal: Either<Int, String> = Either.Left(42)
        val rightVal: Either<Int, String> = Either.Right("hello")
        val encodedLeft = toStr(untaggedValue(leftVal)).getOrThrow()
        assertEquals("42", encodedLeft)
        assertEquals(leftVal, fromStr(encodedLeft, decoder).getOrThrow())
        val encodedRight = toStr(untaggedValue(rightVal)).getOrThrow()
        assertEquals("\"hello\"", encodedRight)
        assertEquals(rightVal, fromStr(encodedRight, decoder).getOrThrow())
    }

    @Test
    fun serdeUntaggedOptionalTest() {
        val decoder = optionalDecoder(I32Deserialize, StringDeserialize)
        val leftVal: Either<Int, String>? = Either.Left(42)
        val rightVal: Either<Int, String>? = Either.Right("hello")
        val encodedLeft = toStr(optionalValue(leftVal)).getOrThrow()
        assertEquals("42", encodedLeft)
        assertEquals(leftVal, fromStr(encodedLeft, decoder).getOrThrow())
        val encodedRight = toStr(optionalValue(rightVal)).getOrThrow()
        assertEquals("\"hello\"", encodedRight)
        assertEquals(rightVal, fromStr(encodedRight, decoder).getOrThrow())
        val encodedNull = toStr(optionalValue(null)).getOrThrow()
        assertEquals("null", encodedNull)
        assertNull(fromStr(encodedNull, decoder).getOrThrow())
    }

    // Upstream tests `seek` and `read_write` (tmp/either/src/lib.rs:1715-1772) require
    // conditional std::io::{Read, Write, Seek} impls on Either<L, R> (omitted per Either.kt:684-687).
    // Upstream compile-only checks `_unsized_ref_propagation` and `_unsized_std_propagation`
    // (tmp/either/src/lib.rs:1805-1826) test Rust DST AsRef/AsMut trait propagation, which has no Kotlin equivalent.
}

class IntoEitherTest {
    @Test
    fun intoEither() {
        val x = 0
        assertEquals(Either.Left(0), x.intoEither(true))
        assertEquals(Either.Right(0), x.intoEither(false))
    }

    @Test
    fun intoEitherWith() {
        fun isEven(x: Int): Boolean = x % 2 == 0

        assertEquals(Either.Left(0), 0.intoEitherWith { isEven(it) })
        assertEquals(Either.Right(1), 1.intoEitherWith { isEven(it) })
    }
}

private fun <L, R> untaggedDecoder(left: Deserialize<L>, right: Deserialize<R>): Deserialize<Either<L, R>> =
    object : Deserialize<Either<L, R>> {
        override fun <D : Deserializer> deserialize(deserializer: D) = decodeUntagged(deserializer, left, right)
    }

private fun <L, R> optionalDecoder(left: Deserialize<L>, right: Deserialize<R>): Deserialize<Either<L, R>?> =
    object : Deserialize<Either<L, R>?> {
        override fun <D : Deserializer> deserialize(deserializer: D) = decodeOptional(deserializer, left, right)
    }

private fun intValue(value: Int): Serialize =
    object : Serialize {
        override fun <Ok> serialize(serializer: Serializer<Ok>) = serializer.serializeI32(value)
    }

private fun stringValue(value: String): Serialize =
    object : Serialize {
        override fun <Ok> serialize(serializer: Serializer<Ok>) = serializer.serializeStr(value)
    }

private fun untaggedValue(value: Either<Int, String>): Serialize =
    object : Serialize {
        override fun <Ok> serialize(serializer: Serializer<Ok>): SerdeResult<Ok> = encodeUntagged(value, serializer, ::intValue, ::stringValue)
    }

private fun optionalValue(value: Either<Int, String>?): Serialize =
    object : Serialize {
        override fun <Ok> serialize(serializer: Serializer<Ok>): SerdeResult<Ok> = encodeOptional(value, serializer, ::intValue, ::stringValue)
    }
