package ru.nsu.photoflow.presentation.route

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ru.nsu.photoflow.application.service.SolverService
import ru.nsu.photoflow.presentation.dto.BuildPipelineRequest
import ru.nsu.photoflow.presentation.dto.ChoiceResponse
import ru.nsu.photoflow.presentation.dto.FindPipelinesRequest
import ru.nsu.photoflow.presentation.dto.NoPlanResponse
import ru.nsu.photoflow.presentation.dto.PipelineDraft
import ru.nsu.photoflow.presentation.dto.PlanResponse
import ru.nsu.photoflow.presentation.dto.SolverOption
import ru.nsu.photoflow.solver.FindPipelinesResult

fun Route.solverRoutes(service: SolverService) {
    route("/api/v1/solver") {
        post("/find") {
            val request = call.receiveModel<FindPipelinesRequest>()
            val (id, result) = service.find(request.inputType, request.outputType, request.outputTags)
            when (result) {
                is FindPipelinesResult.Success -> {
                    val choices =
                        result.choices.map { choice ->
                            val options = choice.options.map { SolverOption(it.id, it.description) }
                            ChoiceResponse(choice.description, options)
                        }
                    call.respond(PlanResponse(checkNotNull(id), choices, result.truncated))
                }
                is FindPipelinesResult.Impossible -> call.respond(NoPlanResponse("impossible", result.reason))
                is FindPipelinesResult.Truncated -> call.respond(NoPlanResponse("truncated", result.reason))
            }
        }
        post("/build") {
            val request = call.receiveModel<BuildPipelineRequest>()
            val draft = service.build(request.planId, request.selectedOptionIds, request.inputPath)
            call.respond(PipelineDraft(draft.params, draft.blocks, draft.connections))
        }
    }
}
