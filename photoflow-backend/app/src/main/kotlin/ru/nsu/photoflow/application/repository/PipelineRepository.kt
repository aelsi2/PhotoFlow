package ru.nsu.photoflow.application.repository

import ru.nsu.photoflow.core.pipeline.Pipeline

interface PipelineRepository {
    fun create(name: String): Pipeline

    fun update(pipeline: Pipeline): PipelineUpdateResult

    fun findAll(): List<Pipeline>

    fun findById(id: UInt): Pipeline?

    fun deleteById(id: UInt): Boolean
}
