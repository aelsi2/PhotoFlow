package ru.nsu.photoflow.core.pipeline

import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.parameters.BoolType
import ru.nsu.photoflow.core.parameters.BoolValue
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.EnumValue
import ru.nsu.photoflow.core.parameters.EnumVariantInfo
import ru.nsu.photoflow.core.parameters.NumberType
import ru.nsu.photoflow.core.parameters.NumberValue
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import kotlin.test.Test
import kotlin.test.assertEquals

class PipelineDataSerializationTest {
    private val json = ModelSerializer.FILE

    @Test
    fun empty() {
        val pipelineData = PipelineData(
            name = "",
            directory = null,
            params = ParamSchema(),
            blocks = BlockSet(),
            connections = setOf(),
        )
        val expected = json.parseToJsonElement(
            """
            {
              "name": "",
              "directory": null,
              "params": [],
              "blocks": [],
              "connections": []
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(pipelineData))

        assertEquals(expected, actual)
    }

    @Test
    fun params() {
        val pipelineData = PipelineData(
            name = "My pipeline",
            directory = null,
            params = ParamSchema(
                ParamDefinition(
                    key = "foo",
                    label = "Foo",
                    type = BoolType,
                    defaultValue = BoolValue(false),
                    bindable = false
                ),
                ParamDefinition(
                    key = "bar",
                    label = "Bar",
                    type = EnumType(EnumVariantInfo("YES"), EnumVariantInfo("NO")),
                    defaultValue = EnumValue("YES"),
                    bindable = false
                ),
                ParamDefinition(
                    key = "baz",
                    label = "Baz",
                    type = NumberType.DEFAULT,
                    defaultValue = NumberValue(0.0),
                    bindable = false
                )
            ),
            blocks = BlockSet(),
            connections = setOf(),
        )
        val expected = json.parseToJsonElement(
            """
            {
              "name": "My pipeline",
              "directory": null,
              "params": [
                {
                  "key": "foo",
                  "label": "Foo",
                  "type": {"type": "bool"},
                  "defaultValue": {"type": "bool", "value": false},
                  "bindable": false
                },
                {
                  "key": "bar",
                  "label": "Bar",
                  "type": {"type": "enum", "variants": [{"key": "YES", "label": "YES"}, {"key": "NO", "label": "NO"}]},
                  "defaultValue": {"type": "variant", "value": "YES"},
                  "bindable": false
                },
                {
                  "key": "baz",
                  "label": "Baz",
                  "type": {"type": "number", "minValue": null, "maxValue": null, "step": null},
                  "defaultValue": {"type": "number", "value": 0.0},
                  "bindable": false
                }
              ],
              "blocks": [],
              "connections": []
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(pipelineData))

        assertEquals(expected, actual)
    }

    @Test
    fun blocks() {
        val pipelineData = PipelineData(
            name = "My pipeline",
            directory = null,
            params = ParamSchema(),
            blocks = BlockSet(
                Block(
                    id = 1u,
                    position = BlockPosition(10.0, 10.0),
                    typeId = BlockTypeId.User(123u),
                    params = ParamValueSet()
                ),
                Block(
                    id = 2u,
                    position = BlockPosition(20.0, 10.0),
                    typeId = BlockTypeId.User(124u),
                    params = ParamValueSet()
                )
            ),
            connections = setOf(),
        )
        val expected = json.parseToJsonElement(
            """
            {
              "name": "My pipeline",
              "directory": null,
              "params": [],
              "blocks": [
                {
                  "id": 1,
                  "position": {"x": 10.0, "y": 10.0},
                  "typeId": {"type":"user", "id":123},
                  "params": {}
                },
                {
                  "id": 2,
                  "position": {"x": 20.0, "y": 10.0},
                  "typeId": {"type":"user", "id":124},
                  "params": {}
                }
              ],
              "connections": []
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(pipelineData))

        assertEquals(expected, actual)
    }

    @Test
    fun connections() {
        val pipelineData = PipelineData(
            name = "My pipeline",
            directory = null,
            params = ParamSchema(),
            blocks = BlockSet(
                Block(
                    id = 1u,
                    position = BlockPosition(10.0, 10.0),
                    typeId = BlockTypeId.Builtin(BuiltinBlockTypeId.SPLIT),
                    params = ParamValueSet()
                ),
                Block(
                    id = 2u,
                    position = BlockPosition(20.0, 10.0),
                    typeId = BlockTypeId.Builtin(BuiltinBlockTypeId.COLLECT),
                    params = ParamValueSet()
                )
            ),
            connections = setOf(
                Connection(
                    fromId = 1u,
                    toId = 2u,
                    fromPort = "element",
                    toPort = "element"
                )
            ),
        )

        val expected = json.parseToJsonElement(
            """
            {
              "name": "My pipeline",
              "directory": null,
              "params": [],
              "blocks": [
                {
                  "id": 1,
                  "position": {"x": 10.0, "y": 10.0},
                  "typeId": {"type":"builtin", "builtinId":"SPLIT"},
                  "params": {}
                },
                {
                  "id": 2,
                  "position": {"x": 20.0, "y": 10.0},
                  "typeId": {"type":"builtin", "builtinId":"COLLECT"},
                  "params": {}
                }
              ],
              "connections": [
                {
                  "fromId": 1,
                  "toId": 2,
                  "fromPort": "element",
                  "toPort": "element"
                }
              ]
            }
        """
        )
        val actual = json.parseToJsonElement(json.encodeToString(pipelineData))

        assertEquals(expected, actual)
    }
}