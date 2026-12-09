package ru.nsu.photoflow.core.pipeline

import ru.nsu.photoflow.core.parameters.BoolValue
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.FilePathValue
import ru.nsu.photoflow.core.parameters.ListValue
import ru.nsu.photoflow.core.parameters.NumberValue
import ru.nsu.photoflow.core.parameters.ParamBinding
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.parameters.StringValue
import ru.nsu.photoflow.core.serialization.ModelSerializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.to

class ParamValueSetSerializationTest {
    private val json = ModelSerializer.FILE

    @Test
    fun empty() {
        val paramSet = ParamValueSet()
        val expected = json.parseToJsonElement(
            """
            {}
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun boolParam() {
        val paramSet = ParamValueSet(
            "foo" to BoolValue(true)
        )
        val expected = json.parseToJsonElement(
            """
            {
              "foo": {"type": "bool", "value": true}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun numberParam() {
        val paramSet = ParamValueSet(
            "bar" to NumberValue(69420.0)
        )
        val expected = json.parseToJsonElement(
            """
            {
              "bar": {"type": "number", "value": 69420.0}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun stringParam() {
        val paramSet = ParamValueSet(
            "baz" to StringValue("Hello, world!")
        )
        val expected = json.parseToJsonElement(
            """
            {
              "baz": {"type": "string", "value": "Hello, world!"}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun filePathParam() {
        val paramSet = ParamValueSet(
            "fiz" to FilePathValue("/home/pesikot/file.png")
        )
        val expected = json.parseToJsonElement(
            """
            {
              "fiz": {"type": "filePath", "value": "/home/pesikot/file.png"}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun listParam() {
        val paramSet = ParamValueSet(
            "buzz" to ListValue(
                FilePathValue("/home/pesikot/files/1.png"),
                FilePathValue("/home/pesikot/files/2.png"),
                FilePathValue("/home/pesikot/files/3.png"),
                FilePathValue("/home/pesikot/files/4.png"),
                FilePathValue("/home/pesikot/files/5.png"),
            )
        )
        val expected = json.parseToJsonElement(
            """
            {
              "buzz": {"type": "list", "value": [
                {"type": "filePath", "value": "/home/pesikot/files/1.png"},
                {"type": "filePath", "value": "/home/pesikot/files/2.png"},
                {"type": "filePath", "value": "/home/pesikot/files/3.png"},
                {"type": "filePath", "value": "/home/pesikot/files/4.png"},
                {"type": "filePath", "value": "/home/pesikot/files/5.png"}
              ]}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun enumVariantParam() {
        val paramSet = ParamValueSet(
            "a" to EnumValue("SKIBIDI"),
            "b" to EnumValue("DOP"),
            "c" to EnumValue("DOP_DOP"),
            "d" to EnumValue("YES"),
            "e" to EnumValue("NO"),
        )
        val expected = json.parseToJsonElement(
            """
            {
              "a": {"type": "variant", "value": "SKIBIDI"},
              "b": {"type": "variant", "value": "DOP"},
              "c": {"type": "variant", "value": "DOP_DOP"},
              "d": {"type": "variant", "value": "YES"},
              "e": {"type": "variant", "value": "NO"}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun paramBinding() {
        val paramSet = ParamValueSet(
            "myFoo" to ParamBinding("foo"),
        )
        val expected = json.parseToJsonElement(
            """
            {
              "myFoo": {"type": "binding", "targetKey": "foo"}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }

    @Test
    fun mixedTypes() {
        val paramSet = ParamValueSet(
            "foo" to BoolValue(false),
            "bar" to NumberValue(676767.0),
            "baz" to StringValue("Goodbye, world =("),
            "fiz" to FilePathValue("C:\\Users\\Pesikot\\file.png"),
            "sus" to EnumValue("YES_YES"),
            "buzz" to ListValue(
                BoolValue(true),
                FilePathValue("C:\\Users\\Pesikot\\files\\2.png"),
                StringValue("C:\\Users\\Pesikot\\files\\3.png"),
                NumberValue(4.0),
                EnumValue("FIVE"),
            ),
            "myBar" to ParamBinding("bar"),
        )
        val expected = json.parseToJsonElement(
            """
            {
              "foo": {"type": "bool", "value": false},
              "bar": {"type": "number", "value": 676767.0},
              "baz": {"type": "string", "value": "Goodbye, world =("},
              "fiz": {"type": "filePath", "value": "C:\\Users\\Pesikot\\file.png"},
              "sus": {"type": "variant", "value": "YES_YES"},
              "buzz": {"type": "list", "value": [
                {"type": "bool", "value": true},
                {"type": "filePath", "value": "C:\\Users\\Pesikot\\files\\2.png"},
                {"type": "string", "value": "C:\\Users\\Pesikot\\files\\3.png"},
                {"type": "number", "value": 4.0},
                {"type": "variant", "value": "FIVE"}
              ]},
              "myBar": {"type": "binding", "targetKey": "bar"}
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(paramSet))

        assertEquals(expected, actual)
    }
}