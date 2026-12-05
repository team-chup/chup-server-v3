package team.themoment.thup.domain.program.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import team.themoment.thup.domain.program.dto.ProgramApplicantResponse
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.service.ApplyProgramService
import team.themoment.thup.domain.program.service.CancelProgramApplicationService
import team.themoment.thup.domain.program.service.CreateProgramService
import team.themoment.thup.domain.program.service.DeleteProgramService
import team.themoment.thup.domain.program.service.ModifyProgramService
import team.themoment.thup.domain.program.service.QueryProgramApplicantsService
import team.themoment.thup.domain.program.service.QueryProgramsService
import team.themoment.thup.domain.program.service.QueryUpcomingProgramsService
import java.time.LocalDateTime

@RestController
@Tag(name = "Program", description = "교내 취업 프로그램 API")
class ProgramController(
    private val queryUpcomingProgramsService: QueryUpcomingProgramsService,
    private val applyProgramService: ApplyProgramService,
    private val cancelProgramApplicationService: CancelProgramApplicationService,
    private val queryProgramsService: QueryProgramsService,
    private val queryProgramApplicantsService: QueryProgramApplicantsService,
    private val createProgramService: CreateProgramService,
    private val modifyProgramService: ModifyProgramService,
    private val deleteProgramService: DeleteProgramService,
) {
    @Operation(
        summary = "다가오는 프로그램 목록",
        description = "아직 시작하지 않은 교내 취업 프로그램을 일시 오름차순으로 조회합니다. applied는 로그인한 학생의 신청 여부입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
    )
    @GetMapping("/api/programs")
    fun queryUpcomingPrograms(
        @AuthenticationPrincipal user: OAuth2User,
    ): List<StudentProgramResponse> = queryUpcomingProgramsService.execute(user)

    @Operation(summary = "프로그램 신청", description = "교내 취업 프로그램에 신청합니다. 프로그램 시작 전까지만 신청할 수 있습니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "신청 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "프로그램 또는 사용자를 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "이미 신청했거나, 정원이 마감됐거나, 이미 시작한 프로그램"),
    )
    @PostMapping("/api/programs/{programId}/applications")
    fun applyProgram(
        @AuthenticationPrincipal user: OAuth2User,
        @PathVariable programId: Long,
    ): StudentProgramResponse = applyProgramService.execute(user, programId)

    @Operation(summary = "프로그램 신청 취소", description = "교내 취업 프로그램 신청을 취소합니다. 프로그램 시작 전까지만 취소할 수 있습니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "취소 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "프로그램 또는 신청 내역을 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "이미 시작한 프로그램"),
    )
    @DeleteMapping("/api/programs/{programId}/applications")
    fun cancelProgramApplication(
        @AuthenticationPrincipal user: OAuth2User,
        @PathVariable programId: Long,
    ): StudentProgramResponse = cancelProgramApplicationService.execute(user, programId)

    @Operation(summary = "프로그램 목록(관리자)", description = "교내 취업 프로그램 전체 목록을 일시 내림차순으로 조회합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/api/admin/programs")
    fun queryPrograms(): List<ProgramResponse> = queryProgramsService.execute()

    @Operation(summary = "프로그램 신청자 목록", description = "교내 취업 프로그램 신청자를 신청 순으로 조회합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @GetMapping("/api/admin/programs/{programId}/applicants")
    fun queryProgramApplicants(
        @PathVariable programId: Long,
    ): List<ProgramApplicantResponse> = queryProgramApplicantsService.execute(programId)

    @Operation(
        summary = "프로그램 등록",
        description =
            "교내 취업 프로그램을 등록합니다. title(최대 100자), startAt(ISO-8601, KST), capacity(1 이상)는 필수입니다. " +
                "신청 인원은 학생 신청으로만 바뀌며, 남은자리는 capacity - enrolledCount로 계산합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락 또는 잘못된 정원"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @PostMapping("/api/admin/programs")
    fun createProgram(
        @RequestBody request: ProgramRequest,
    ): ProgramResponse = createProgramService.execute(request.title, request.startAt, request.capacity)

    @Operation(
        summary = "프로그램 수정",
        description = "교내 취업 프로그램을 수정합니다. 필수값은 등록과 같으며, 정원을 현재 신청 인원보다 적게 줄이면 400을 반환합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락 또는 잘못된 정원"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @PatchMapping("/api/admin/programs/{programId}")
    fun modifyProgram(
        @PathVariable programId: Long,
        @RequestBody request: ProgramRequest,
    ): ProgramResponse = modifyProgramService.execute(programId, request.title, request.startAt, request.capacity)

    @Operation(summary = "프로그램 삭제", description = "교내 취업 프로그램과 그 신청 내역을 삭제합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "삭제 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @DeleteMapping("/api/admin/programs/{programId}")
    fun deleteProgram(
        @PathVariable programId: Long,
    ) {
        deleteProgramService.execute(programId)
    }

    data class ProgramRequest(
        val title: String?,
        val startAt: LocalDateTime?,
        val capacity: Int?,
    )
}
