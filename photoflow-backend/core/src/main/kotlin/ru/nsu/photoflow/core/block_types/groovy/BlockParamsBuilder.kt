package ru.nsu.photoflow.core.block_types.groovy

import groovy.lang.Closure
import org.codehaus.groovy.runtime.InvokerHelper
import ru.nsu.photoflow.core.artifact_types.FileType
import ru.nsu.photoflow.core.parameters.BoolType
import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.FilePathType
import ru.nsu.photoflow.core.parameters.ListType
import ru.nsu.photoflow.core.parameters.NumberType
import ru.nsu.photoflow.core.parameters.ParamType
import ru.nsu.photoflow.core.parameters.ParamValue
import ru.nsu.photoflow.core.parameters.ParamValue.Companion.toRaw
import ru.nsu.photoflow.core.parameters.ParamValueSet
import ru.nsu.photoflow.core.parameters.PrimitiveType
import ru.nsu.photoflow.core.parameters.StringType
import ru.nsu.photoflow.core.signature.ParamDefinition
import ru.nsu.photoflow.core.signature.ParamSchema
import kotlin.apply

class BlockParamsBuilder(params: ParamValueSet) {
    private val previousParams = params.mapValues { (_, value) -> value.toRaw() }
    private val paramBuilders = ArrayList<BaseParamBuilder>()

    inner class Dsl {
        val params: Map<String, Any>
            get() = previousParams
        val list = ListDsl()

        fun boolean(key: CharSequence) = BooleanParamBuilder(key.toString()).also(::addBuilder).makeDsl()
        fun file(key: CharSequence) = FileParamBuilder(key.toString()).also(::addBuilder).makeDsl()
        fun string(key: CharSequence) = StringParamBuilder(key.toString()).also(::addBuilder).makeDsl()
        fun number(key: CharSequence) = NumberParamBuilder(key.toString()).also(::addBuilder).makeDsl()
        fun choice(key: CharSequence) = ChoiceParamBuilder(key.toString()).also(::addBuilder).makeDsl()
    }

    inner class ListDsl {
        fun boolean(key: CharSequence) = BooleanParamBuilder(key.toString())
            .let { ListParamBuilder(it.key, it) }
            .also(::addBuilder).makeDsl()

        fun file(key: CharSequence) = FileParamBuilder(key.toString())
            .let { ListParamBuilder(it.key, it) }
            .also(::addBuilder).makeDsl()

        fun string(key: CharSequence) = StringParamBuilder(key.toString())
            .let { ListParamBuilder(it.key, it) }
            .also(::addBuilder).makeDsl()

        fun number(key: CharSequence) = NumberParamBuilder(key.toString())
            .let { ListParamBuilder(it.key, it) }
            .also(::addBuilder).makeDsl()

        fun choice(key: CharSequence) = ChoiceParamBuilder(key.toString())
            .let { ListParamBuilder(it.key, it) }
            .also(::addBuilder).makeDsl()
    }

    private fun addBuilder(builder: BaseParamBuilder) {
        require(paramBuilders.none { it.key == builder.key }) { "Duplicate parameter" }
        paramBuilders.addLast(builder)
    }

    fun build() = ParamSchema(paramBuilders.map(BaseParamBuilder::build))
    fun apply(closure: Closure<*>) = apply {
        closure.delegate = Dsl()
        closure.resolveStrategy = Closure.DELEGATE_FIRST
        closure.call()
    }
}

abstract class BaseParamBuilder(val key: String) {
    protected var label: String = key
    protected var defaultValue: ParamValue? = null
    protected var bindable: Boolean = true

    open inner class Dsl {
        fun display(label: CharSequence) = apply { this@BaseParamBuilder.label = label.toString() }
        fun bindable(value: Boolean = true) = apply { this@BaseParamBuilder.bindable = value }
        fun defaultValue(raw: Any?) = apply { this@BaseParamBuilder.defaultValue = raw?.let(ParamValue::fromRaw) }
    }

    abstract fun makeDsl(): Dsl
    abstract fun buildType(): ParamType

    private fun ParamValue.checkDefault(key: String) = apply {
        check(buildType().match(this)) {
            "Parameter '$key' has a default value that doesn't match its type"
        }
    }

    fun build(): ParamDefinition {
        return ParamDefinition(
            key = key,
            label = label,
            type = buildType(),
            defaultValue = defaultValue?.checkDefault(key),
            bindable = bindable,
        )
    }
}

class BooleanParamBuilder(key: String) : BaseParamBuilder(key) {
    override fun makeDsl() = Dsl()
    override fun buildType(): ParamType = BoolType
}

class FileParamBuilder(key: String) : BaseParamBuilder(key) {
    private var fileTypes = ArrayList<FileType>()

    inner class FilePathDsl : Dsl() {
        fun orType(fileType: FileType) = apply { this@FileParamBuilder.fileTypes.addLast(fileType) }
        fun type(fileType: FileType) = apply {
            val fileTypes = this@FileParamBuilder.fileTypes
            fileTypes.clear()
            fileTypes.addLast(fileType)
        }
    }

    override fun makeDsl() = FilePathDsl()
    override fun buildType() = if (fileTypes.isEmpty()) FilePathType.DEFAULT else FilePathType(fileTypes)
}

class StringParamBuilder(key: String) : BaseParamBuilder(key) {
    private var allowEmpty: Boolean = true

    inner class StringDsl : Dsl() {
        fun allowEmpty(value: Boolean) = apply { this@StringParamBuilder.allowEmpty = value }
    }

    override fun makeDsl() = StringDsl()
    override fun buildType() = if (allowEmpty) StringType.DEFAULT else StringType.NO_EMPTY
}

class NumberParamBuilder(key: String) : BaseParamBuilder(key) {
    private var minValue: Double? = null
    private var maxValue: Double? = null
    private var step: Double? = null

    inner class NumberDsl : Dsl() {
        fun min(value: Number) = apply { this@NumberParamBuilder.minValue = value.toDouble() }
        fun max(value: Number) = apply { this@NumberParamBuilder.maxValue = value.toDouble() }
        fun range(min: Number, max: Number) = this.min(min).max(max)
        fun step(value: Number) = apply { this@NumberParamBuilder.step = value.toDouble() }
    }

    override fun makeDsl() = NumberDsl()
    override fun buildType() = NumberType(minValue, maxValue, step)
}

class ChoiceParamBuilder(key: String) : BaseParamBuilder(key) {
    private var enumType: EnumType? = null

    inner class ChoiceDsl : Dsl() {
        fun variants(enumType: EnumType) = apply { this@ChoiceParamBuilder.enumType = enumType }
    }

    override fun makeDsl() = ChoiceDsl()
    override fun buildType() = requireNotNull(enumType) {
        "Choice parameter '$key' doesn't have its variants specified; create an enum and use variants(...)"
    }
}

class ListParamBuilder(key: String, private val elementBuilder: BaseParamBuilder) : BaseParamBuilder(key) {
    private val elementDsl = elementBuilder.makeDsl()

    inner class ListDsl : Dsl() {
        fun methodMissing(name: String, args: Any?): Any {
            InvokerHelper.invokeMethod(elementDsl, name, args)
            return this
        }
    }

    override fun makeDsl() = ListDsl()
    override fun buildType() = ListType(elementBuilder.buildType() as PrimitiveType)
}
