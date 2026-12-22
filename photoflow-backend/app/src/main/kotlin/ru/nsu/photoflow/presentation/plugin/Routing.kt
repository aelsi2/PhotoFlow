package ru.nsu.photoflow.presentation.plugin

import io.ktor.server.application.Application
import io.ktor.server.routing.routing
import org.koin.ktor.ext.inject
import ru.nsu.photoflow.application.service.BlockTypeService
import ru.nsu.photoflow.application.service.InferenceService
import ru.nsu.photoflow.application.service.PipelineService
import ru.nsu.photoflow.application.service.RunService
import ru.nsu.photoflow.application.service.SolverService
import ru.nsu.photoflow.presentation.route.blockTypeRoutes
import ru.nsu.photoflow.presentation.route.inferenceRoutes
import ru.nsu.photoflow.presentation.route.pipelineRoutes
import ru.nsu.photoflow.presentation.route.runRoutes
import ru.nsu.photoflow.presentation.route.solverRoutes

fun Application.configureRouting() {
    val service by inject<PipelineService>()
    val inference by inject<InferenceService>()
    val types by inject<BlockTypeService>()

    val runs by inject<RunService>()
    val solver by inject<SolverService>()
    routing {
        runRoutes(runs)
        solverRoutes(solver)
        pipelineRoutes(service)
        blockTypeRoutes(types)
        inferenceRoutes(inference)
    }
}
