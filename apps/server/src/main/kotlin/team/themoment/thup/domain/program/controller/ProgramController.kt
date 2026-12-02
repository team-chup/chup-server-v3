package team.themoment.thup.domain.program.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.service.CreateProgramService
import team.themoment.thup.domain.program.service.DeleteProgramService
import team.themoment.thup.domain.program.service.ModifyProgramService
import team.themoment.thup.domain.program.service.QueryProgramsService
import java.time.LocalDateTime

@RestController
@RequestMapping("/api/admin/programs")
@Tag(name = "Program", description = "교내 취업 프로그램 API")
class ProgramController(
    private val queryProgramsService: QueryProgramsService,
    private val createProgramService: CreateProgramService,
    private val modifyProgramService: ModifyProgramService,
    private val deleteProgramService: DeleteProgramService,
) {
    @Operation(summary = "프로그램 목록", description = "교내 취업 프로그램 전체 목록을 일시 내림차순으로 조회합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping
    fun queryPrograms(): List<ProgramResponse> = queryProgramsService.execute()

    @Operation(
        summary = "프로그램 등록",
        description =
            "교내 취업 프로그램을 등록합니다. title(최대 100자), startAt(ISO-8601, KST), capacity(1 이상)는 필수이고, " +
                "enrolledCount(신청 인원)는 생략하면 0입니다. 남은자리는 capacity - enrolledCount로 계산합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락 또는 잘못된 정원·신청 인원"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @PostMapping
    fun createProgram(
        @RequestBody request: ProgramRequest,
    ): ProgramResponse = createProgramService.execute(request.title, request.startAt, request.capacity, request.enrolledCount)

    @Operation(
        summary = "프로그램 수정",
        description = "교내 취업 프로그램을 수정합니다. 필수값은 등록과 같으며, enrolledCount를 생략하면 기존 신청 인원을 유지합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락 또는 잘못된 정원·신청 인원"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @PatchMapping("/{programId}")
    fun modifyProgram(
        @PathVariable programId: Long,
        @RequestBody request: ProgramRequest,
    ): ProgramResponse = modifyProgramService.execute(programId, request.title, request.startAt, request.capacity, request.enrolledCount)

    @Operation(summary = "프로그램 삭제", description = "교내 취업 프로그램을 삭제합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "삭제 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @DeleteMapping("/{programId}")
    fun deleteProgram(
        @PathVariable programId: Long,
    ) {
        deleteProgramService.execute(programId)
    }

    data class ProgramRequest(
        val title: String?,
        val startAt: LocalDateTime?,
        val capacity: Int?,
        val enrolledCount: Int?,
    )
}
