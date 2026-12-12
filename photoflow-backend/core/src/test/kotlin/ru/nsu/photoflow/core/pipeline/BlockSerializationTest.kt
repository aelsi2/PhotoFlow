package ru.nsu.photoflow.core.pipeline

import ru.nsu.photoflow.core.serialization.ModelSerializer
import ru.nsu.photoflow.core.block_types.BlockTypeId
import ru.nsu.photoflow.core.block_types.BuiltinBlockTypeId
import ru.nsu.photoflow.core.parameters.BoolValue
import ru.nsu.photoflow.core.parameters.NumberValue
import ru.nsu.photoflow.core.parameters.ParamValueSet
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockSerializationTest {
    private val json = ModelSerializer.FILE

    @Test
    fun empty() {
        val block = Block(
            id = 0u,
            position = BlockPosition(0.0, 0.0),
            typeId = BlockTypeId.User(0u),
            params = ParamValueSet()
        )

        val expected = json.parseToJsonElement("""
            {
                "id": 0,
                "position": {"x": 0.0, "y": 0.0},
                "typeId": {"type":"user", "id":0},
                "params": {}
            }
        """)
        val actual = json.parseToJsonElement(json.encodeToString(block))

        assertEquals(expected, actual)
    }

    @Test
    fun userType() {
        val block = Block(
            id = 123u,
            position = BlockPosition(12.0, 34.0),
            typeId = BlockTypeId.User(69u),
            params = ParamValueSet()
        )

        val expected = json.parseToJsonElement("""
            {
                "id": 123,
                "position": {"x": 12.0, "y": 34.0},
                "typeId": {"type":"user", "id":69},
                "params": {}
            }
        """)
        val actual = json.parseToJsonElement(json.encodeToString(block))

        assertEquals(expected, actual)
    }

    @Test
    fun builtinType() {
        val block = Block(
            id = 124u,
            position = BlockPosition(12.0, 44.0),
            typeId = BlockTypeId.Builtin(BuiltinBlockTypeId.COLLECT),
            params = ParamValueSet()
        )

        val expected = json.parseToJsonElement("""
            {
                "id": 124,
                "position": {"x": 12.0, "y": 44.0},
                "typeId": {"type":"builtin", "builtinId":"COLLECT"},
                "params": {}
            }
        """)
        val actual = json.parseToJsonElement(json.encodeToString(block))

        assertEquals(expected, actual)
    }


    @Test
    fun withParams() {
        val block = Block(
            id = 125u,
            position = BlockPosition(22.0, 34.0),
            typeId = BlockTypeId.User(67u),
            params = ParamValueSet(
                "highQuality" to BoolValue(true),
                "strength" to NumberValue(9000.0)
            )
        )

        val expected = json.parseToJsonElement("""
            {
                "id": 125,
                "position": {"x": 22.0, "y": 34.0},
                "typeId": {"type":"user", "id":67},
                "params": {
                  "highQuality": {"type": "bool", "value": true},
                  "strength": {"type": "number", "value": 9000.0}
                }
            }
        """)
        val actual = json.parseToJsonElement(json.encodeToString(block))

        assertEquals(expected, actual)
    }
}