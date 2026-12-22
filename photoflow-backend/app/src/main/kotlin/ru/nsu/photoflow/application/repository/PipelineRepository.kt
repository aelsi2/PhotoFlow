package ru.nsu.photoflow.application.repository

import ru.nsu.photoflow.core.pipeline.Pipeline
import ru.nsu.photoflow.core.pipeline.PipelineData

interface PipelineRepository {
    fun create(data: PipelineData): Pipeline

    fun update(pipeline: Pipeline): PipelineUpdateResult

    fun findAll(): List<Pipeline>

    fun findById(id: UInt): Pipeline?

    fun deleteById(id: UInt): Boolean
}
