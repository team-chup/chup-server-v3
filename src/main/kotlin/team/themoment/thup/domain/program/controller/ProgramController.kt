package team.themoment.thup.domain.program.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.core.io.Resource
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.MyProgramApplicationResponse
import team.themoment.thup.domain.program.dto.ProgramApplicantResponse
import team.themoment.thup.domain.program.dto.ProgramAttendanceResponse
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.dto.ProgramWriteRequest
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.dto.StudentProgramSummaryResponse
import team.themoment.thup.domain.program.entity.ProgramAttendance
import team.themoment.thup.domain.program.entity.constant.ProgramRecruitmentStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import team.themoment.thup.domain.program.service.ApplyProgramService
import team.themoment.thup.domain.program.service.CancelProgramApplicationService
import team.themoment.thup.domain.program.service.ChangeProgramStatusService
import team.themoment.thup.domain.program.service.CreateProgramService
import team.themoment.thup.domain.program.service.DeleteProgramService
import team.themoment.thup.domain.program.service.ExportProgramApplicantsService
import team.themoment.thup.domain.program.service.ManageProgramApplicantsService
import team.themoment.thup.domain.program.service.ModifyProgramService
import team.themoment.thup.domain.program.service.QueryMyProgramApplicationsService
import team.themoment.thup.domain.program.service.QueryProgramApplicantsService
import team.themoment.thup.domain.program.service.QueryProgramsService
import team.themoment.thup.domain.program.service.QueryStudentProgramsService
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.storage.FileDownloadResponses

@RestController
@Tag(name = "Program", description = "교내 취업 프로그램 API")
class ProgramController(
    private val queryStudentProgramsService: QueryStudentProgramsService,
    private val applyProgramService: ApplyProgramService,
    private val cancelProgramApplicationService: CancelProgramApplicationService,
    private val queryProgramsService: QueryProgramsService,
    private val queryMyProgramApplicationsService: QueryMyProgramApplicationsService,
    private val queryProgramApplicantsService: QueryProgramApplicantsService,
    private val createProgramService: CreateProgramService,
    private val modifyProgramService: ModifyProgramService,
    private val deleteProgramService: DeleteProgramService,
    private val changeProgramStatusService: ChangeProgramStatusService,
    private val manageProgramApplicantsService: ManageProgramApplicantsService,
    private val exportProgramApplicantsService: ExportProgramApplicantsService,
) {
    @Operation(
        summary = "프로그램 목록",
        description =
            "교내 취업 프로그램 목록을 조회합니다. 취소된 프로그램은 제외합니다. " +
                "type(LECTURE 특강 / MENTORING 멘토링 / MOCK_INTERVIEW 모의면접 / COMPANY_BRIEFING 기업설명회 / ETC 기타)과 " +
                "status(OPEN 모집중 / CLOSED 마감 / ENDED 종료)로 거를 수 있으며, 생략하면 전체를 반환합니다. " +
                "status는 현재 시각 기준으로, 신청 마감이 지나면 CLOSED, 프로그램이 시작하면 ENDED입니다. " +
                "모집중 → 마감 → 종료 순으로 정렬하며, 모집중·마감은 진행 일시가 가까운 순, 종료는 최근 순으로 50개까지만 반환합니다. " +
                "applicationStartAt은 신청 시작 시각(null이면 등록 직후부터)으로, 신청 시작 전에는 status가 OPEN이어도 applicable이 false입니다. " +
                "applicationDeadline은 신청 마감 시각(따로 정하지 않았으면 진행 일시), applicationDDay는 마감까지 남은 일수(마감 당일 0, 모집중이 아니면 null)입니다. " +
                "eligible은 로그인한 학생이 대상 학년인지, applicable은 지금 신청할 수 있는지입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "400", description = "잘못된 유형 또는 상태 필터"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "사용자를 찾을 수 없음"),
    )
    @GetMapping("/api/programs")
    fun queryStudentPrograms(
        @AuthenticationPrincipal user: OAuth2User,
        @RequestParam(required = false) type: ProgramType?,
        @RequestParam(required = false) status: ProgramRecruitmentStatus?,
    ): List<StudentProgramSummaryResponse> = queryStudentProgramsService.execute(user, type, status)

    @Operation(
        summary = "내 프로그램 신청 현황",
        description =
            "로그인한 학생의 프로그램 신청 내역을 신청일시 내림차순으로 조회합니다. " +
                "status는 APPLIED(신청완료), WAITLISTED(대기), CONFIRMED(확정), REJECTED(미선발), " +
                "CANCELLED(취소), ATTENDED(출석), ABSENT(불참) 중 하나입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
    )
    @GetMapping("/api/programs/me")
    fun queryMyProgramApplications(
        @AuthenticationPrincipal user: OAuth2User,
    ): List<MyProgramApplicationResponse> = queryMyProgramApplicationsService.execute(user)

    @Operation(
        summary = "프로그램 신청",
        description =
            "모집 중인 프로그램에 신청합니다. 선착순은 즉시 확정되고 정원이 차면 대기 신청(WAITLISTED)이 되며, " +
                "취소자가 생기면 신청 순으로 자동 확정됩니다. 검토 후 선발은 관리자가 선발할 때까지 대기합니다.",
    )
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

    @Operation(summary = "프로그램 신청 취소", description = "교내 취업 프로그램 신청을 취소합니다. 신청 마감 전까지만 취소할 수 있으며, 확정 신청을 취소하면 대기자가 자동 확정됩니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "취소 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "프로그램 또는 신청 내역을 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "신청 마감 이후이거나 취소할 수 없는 신청"),
    )
    @DeleteMapping("/api/programs/{programId}/applications")
    fun cancelProgramApplication(
        @AuthenticationPrincipal user: OAuth2User,
        @PathVariable programId: Long,
    ): StudentProgramResponse = cancelProgramApplicationService.execute(user, programId)

    @Operation(summary = "학생용 프로그램 상세")
    @GetMapping("/api/programs/{programId}")
    fun queryStudentProgram(
        @AuthenticationPrincipal user: OAuth2User,
        @PathVariable programId: Long,
    ): StudentProgramResponse = queryProgramsService.queryStudentDetail(programId, user.userId)

    @Operation(summary = "학생용 프로그램 첨부파일 다운로드")
    @GetMapping("/api/programs/{programId}/attachments/{fileId}")
    fun downloadStudentAttachment(
        @PathVariable programId: Long,
        @PathVariable fileId: Long,
    ): ResponseEntity<Resource> = FileDownloadResponses.of(queryProgramsService.downloadAttachment(programId, fileId, admin = false))

    @Operation(summary = "프로그램 목록(관리자)", description = "교내 취업 프로그램 전체 목록을 일시 내림차순으로 조회합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/api/admin/programs")
    fun queryPrograms(): List<ProgramResponse> = queryProgramsService.execute()

    @Operation(summary = "프로그램 상세(관리자)")
    @GetMapping("/api/admin/programs/{programId}")
    fun queryProgram(
        @PathVariable programId: Long,
    ): ProgramResponse = queryProgramsService.queryDetail(programId)

    @Operation(summary = "프로그램 첨부파일 다운로드(관리자)")
    @GetMapping("/api/admin/programs/{programId}/attachments/{fileId}")
    fun downloadAdminAttachment(
        @PathVariable programId: Long,
        @PathVariable fileId: Long,
    ): ResponseEntity<Resource> = FileDownloadResponses.of(queryProgramsService.downloadAttachment(programId, fileId, admin = true))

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
            "교내 취업 프로그램을 등록합니다. title, startAt(ISO-8601, KST), capacity(1 이상), selectionType(FIRST_COME/REVIEW), " +
                "type(LECTURE/MENTORING/MOCK_INTERVIEW/COMPANY_BRIEFING/ETC)은 필수입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락 또는 잘못된 정원"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @PostMapping("/api/admin/programs", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun createProgram(
        @RequestBody request: ProgramWriteRequest,
    ): ProgramResponse = createProgramService.execute(request)

    @Operation(summary = "첨부파일과 함께 프로그램 등록")
    @PostMapping("/api/admin/programs", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun createProgramWithAttachments(
        @RequestPart("program") request: ProgramWriteRequest,
        @RequestPart("attachments", required = false) files: List<MultipartFile>?,
    ): ProgramResponse = createProgramService.execute(request, files.orEmpty())

    @Operation(
        summary = "프로그램 수정",
        description = "프로그램을 수정합니다. 선발 방식은 고정되며, 정원을 확정 인원보다 적게 줄이면 400을 반환합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락 또는 잘못된 정원"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @PatchMapping("/api/admin/programs/{programId}", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun modifyProgram(
        @PathVariable programId: Long,
        @RequestBody request: ProgramWriteRequest,
    ): ProgramResponse = modifyProgramService.execute(programId, request)

    @Operation(summary = "첨부파일과 함께 프로그램 수정", description = "기존 파일을 삭제하려면 program 파트의 removeAttachmentIds에 ID를 지정합니다.")
    @PatchMapping("/api/admin/programs/{programId}", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun modifyProgramWithAttachments(
        @PathVariable programId: Long,
        @RequestPart("program") request: ProgramWriteRequest,
        @RequestPart("attachments", required = false) files: List<MultipartFile>?,
    ): ProgramResponse = modifyProgramService.execute(programId, request, files.orEmpty())

    @Operation(summary = "프로그램 상태 변경")
    @PatchMapping("/api/admin/programs/{programId}/status")
    fun changeProgramStatus(
        @PathVariable programId: Long,
        @RequestBody request: StatusRequest,
    ): ProgramResponse = changeProgramStatusService.execute(programId, request.status)

    @Operation(summary = "프로그램 삭제 또는 취소", description = "신청자가 있으면 신청 내역을 보존하고 프로그램을 취소합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "삭제 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "프로그램을 찾을 수 없음"),
    )
    @DeleteMapping("/api/admin/programs/{programId}")
    fun deleteProgram(
        @PathVariable programId: Long,
    ) = deleteProgramService.execute(programId)

    @Operation(summary = "프로그램 신청자 직접 추가")
    @PostMapping("/api/admin/programs/{programId}/applicants")
    fun addApplicant(
        @PathVariable programId: Long,
        @RequestBody request: AddApplicantRequest,
    ): ProgramApplicantResponse = manageProgramApplicantsService.addStudent(programId, request.userId)

    @Operation(summary = "프로그램 신청자 선발 또는 미선발")
    @PatchMapping("/api/admin/programs/{programId}/applicants/{applicationId}/selection")
    fun selectApplicant(
        @PathVariable programId: Long,
        @PathVariable applicationId: Long,
        @RequestBody request: SelectionRequest,
    ): ProgramApplicantResponse {
        val selected = request.selected ?: throw ExpectedException("선발 여부를 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        return manageProgramApplicantsService.select(programId, applicationId, selected)
    }

    @Operation(summary = "프로그램 출석 기록", description = "attendance를 null로 보내면 기록을 지웁니다.")
    @PatchMapping("/api/admin/programs/{programId}/applicants/{applicationId}/attendance")
    fun recordAttendance(
        @PathVariable programId: Long,
        @PathVariable applicationId: Long,
        @RequestBody request: AttendanceRequest,
    ): ProgramApplicantResponse = manageProgramApplicantsService.recordAttendance(programId, applicationId, request.attendance)

    @Operation(summary = "학생별 프로그램 출석 이력")
    @GetMapping("/api/admin/users/{userId}/program-attendance")
    fun queryAttendance(
        @PathVariable userId: Long,
    ): List<ProgramAttendanceResponse> = manageProgramApplicantsService.queryAttendance(userId)

    @Operation(summary = "프로그램 신청자 명단 엑셀 다운로드")
    @GetMapping("/api/admin/programs/{programId}/applicants/export")
    fun exportApplicants(
        @PathVariable programId: Long,
    ): ResponseEntity<Resource> =
        FileDownloadResponses.of(
            exportProgramApplicantsService.execute(programId),
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
        )

    data class StatusRequest(
        val status: ProgramStatus,
    )

    data class AddApplicantRequest(
        val userId: Long,
    )

    data class SelectionRequest(
        val selected: Boolean?,
    )

    data class AttendanceRequest(
        val attendance: ProgramAttendance?,
    )
}
