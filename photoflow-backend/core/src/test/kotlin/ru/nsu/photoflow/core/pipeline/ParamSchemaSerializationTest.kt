package ru.nsu.photoflow.core.pipeline

import ru.nsu.photoflow.core.artifact_types.BuiltinType
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.parameters.BoolType
import ru.nsu.photoflow.core.parameters.BoolValue
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.EnumVariantInfo
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ListType
import ru.nsu.photoflow.core.parameters.ListValue
import ru.nsu.photoflow.core.parameters.NumberType
import ru.nsu.photoflow.core.parameters.NumberValue
import ru.nsu.photoflow.core.parameters.StringType
import ru.nsu.photoflow.core.parameters.StringValue
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import kotlin.test.Test
import kotlin.test.assertEquals

class ParamSchemaSerializationTest {
    private val json = ModelSerializer.FILE

    @Test
    fun empty() {
        val schema = ParamSchema()
        val expected = json.parseToJsonElement("""
            []
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun boolParam() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "foo",
                label = "Foo",
                type = BoolType,
                defaultValue = BoolValue(false),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "foo",
                "label": "Foo",
                "type": {"type": "bool"},
                "defaultValue": {"type": "bool", "value": false},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun stringParam() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "fooBar",
                label = "FooBar",
                type = StringType.DEFAULT,
                defaultValue = StringValue(""),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "fooBar",
                "label": "FooBar",
                "type": {"type": "string", "allowEmpty": true},
                "defaultValue": {"type": "string", "value": ""},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun stringParamNoEmpty() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "fooBar",
                label = "FooBar",
                type = StringType.NO_EMPTY,
                defaultValue = null,
                bindable = false
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "fooBar",
                "label": "FooBar",
                "type": {"type": "string", "allowEmpty": false},
                "defaultValue": null,
                "bindable": false
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun enumParam() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "bar",
                label = "Bar",
                type = EnumType(EnumVariantInfo("YES"), EnumVariantInfo("NO")),
                defaultValue = EnumValue("YES"),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "bar",
                "label": "Bar",
                "type": {"type": "enum", "variants": [{"key": "YES", "label": "YES"}, {"key": "NO", "label": "NO"}]},
                "defaultValue": {"type": "variant", "value": "YES"},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun filePathParam() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "fiz",
                label = "Fiz",
                type = FilePathType.DEFAULT,
                defaultValue = null,
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "fiz",
                "label": "Fiz",
                "type": {"type": "filePath", "filter": null},
                "defaultValue": null,
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun filePathParamWithFilter() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "buzz",
                label = "Buzz",
                type = FilePathType(listOf(
                    FileType.Builtin(BuiltinType.TIFF),
                    FileType.Builtin(BuiltinType.RAW)
                )),
                defaultValue = null,
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "buzz",
                "label": "Buzz",
                "type": {"type": "filePath", "filter": [
                  {"type": "builtin", "builtinId": "TIFF"},
                  {"type": "builtin", "builtinId": "RAW"}
                ]},
                "defaultValue": null,
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun numberParamNoConstraints() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "baz",
                label = "Baz",
                type = NumberType.DEFAULT,
                defaultValue = NumberValue(0.0),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "baz",
                "label": "Baz",
                "type": {"type": "number", "minValue": null, "maxValue": null, "step": null},
                "defaultValue": {"type": "number", "value": 0.0},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun numberParamWithRange() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "baz",
                label = "Baz",
                type = NumberType(minValue = -10.0, maxValue = 10.0),
                defaultValue = NumberValue(0.0),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "baz",
                "label": "Baz",
                "type": {"type": "number", "minValue": -10.0, "maxValue": 10.0, "step": null},
                "defaultValue": {"type": "number", "value": 0.0},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun listParam() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "fizBaz",
                label = "FizBaz",
                type = ListType(NumberType.DEFAULT),
                defaultValue = ListValue(),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "fizBaz",
                "label": "FizBaz",
                "type": {"type": "list", "elementType": {"type": "number", "minValue": null, "maxValue": null, "step": null}},
                "defaultValue": {"type": "list", "value": []},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }

    @Test
    fun manyParams() {
        val schema = ParamSchema(
            ParamDefinition(
                key = "foo",
                label = "Foo",
                type = BoolType,
                defaultValue = BoolValue(false),
                bindable = true
            ),
            ParamDefinition(
                key = "bar",
                label = "Bar",
                type = EnumType(EnumVariantInfo("YES"), EnumVariantInfo("NO")),
                defaultValue = EnumValue("YES"),
                bindable = true
            ),
            ParamDefinition(
                key = "baz",
                label = "Baz",
                type = NumberType.DEFAULT,
                defaultValue = NumberValue(0.0),
                bindable = true
            )
        )
        val expected = json.parseToJsonElement("""
            [
              {
                "key": "foo",
                "label": "Foo",
                "type": {"type": "bool"},
                "defaultValue": {"type": "bool", "value": false},
                "bindable": true
              },
              {
                "key": "bar",
                "label": "Bar",
                "type": {"type": "enum", "variants": [{"key": "YES", "label": "YES"}, {"key": "NO", "label": "NO"}]},
                "defaultValue": {"type": "variant", "value": "YES"},
                "bindable": true
              },
              {
                "key": "baz",
                "label": "Baz",
                "type": {"type": "number", "minValue": null, "maxValue": null, "step": null},
                "defaultValue": {"type": "number", "value": 0.0},
                "bindable": true
              }
            ]
        """)
        val actual = json.parseToJsonElement(json.encodeToString(schema))

        assertEquals(expected, actual)
    }
}