package ru.nsu.photoflow.core.block_types.groovy

import ru.nsu.photoflow.core.parameters.EnumType
import ru.nsu.photoflow.core.parameters.EnumVariantInfo

class ChoiceBuilder {
    private val variantBuilders = ArrayList<VariantBuilder>()

    inner class Dsl {
        fun variant(key: String): VariantBuilder.Dsl {
            val variantBuilder = VariantBuilder(key)
            variantBuilders.addLast(variantBuilder)
            return variantBuilder.Dsl()
        }
    }

    fun build(): EnumType = variantBuilders.map { it.build() }.let(::EnumType)

    class VariantBuilder(private val key: String) {
        private var label = key

        inner class Dsl {
            fun label(value: String) {
                label = value
            }
        }

        fun build() = EnumVariantInfo(key, label)
    }
}
