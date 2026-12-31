package team.themoment.thup.domain.job.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.core.io.Resource
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.dto.AdminJobPostingResponse
import team.themoment.thup.domain.job.dto.JobPostingDetailResponse
import team.themoment.thup.domain.job.dto.JobPostingSummaryResponse
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.service.CreateJobPostingService
import team.themoment.thup.domain.job.service.ModifyJobPostingService
import team.themoment.thup.domain.job.service.ModifyJobPostingStatusService
import team.themoment.thup.domain.job.service.QueryAdminJobPostingsService
import team.themoment.thup.domain.job.service.QueryAttachmentService
import team.themoment.thup.domain.job.service.QueryJobPostingService
import team.themoment.thup.domain.job.service.QueryJobPostingsService
import team.themoment.thup.global.storage.FileDownloadResponses
import java.time.LocalDate

@RestController
@Tag(name = "Job", description = "채용공고 API")
class JobController(
    private val queryJobPostingsService: QueryJobPostingsService,
    private val queryJobPostingService: QueryJobPostingService,
    private val queryAttachmentService: QueryAttachmentService,
    private val queryAdminJobPostingsService: QueryAdminJobPostingsService,
    private val createJobPostingService: CreateJobPostingService,
    private val modifyJobPostingService: ModifyJobPostingService,
    private val modifyJobPostingStatusService: ModifyJobPostingStatusService,
) {
    @Operation(
        summary = "채용 공고 목록",
        description =
            "모집중인 채용 공고 목록을 검색/필터/정렬하여 조회합니다. 공고별 모집 포지션 목록을 함께 반환합니다. " +
                "모든 필터는 함께(AND) 적용됩니다. " +
                "companyTypes는 여러 개를 보낼 수 있으며(예: companyTypes=MOU&companyTypes=FOREIGN) 그중 하나에 해당하면 포함합니다. " +
                "source를 생략하면 전체, INTERNAL이면 교내 공고, EXTERNAL이면 외부 공고만 조회합니다. " +
                "sort를 생략하면 MOU 기업 공고를 맨 위에 고정하고, deadline_asc를 보내면 고정 없이 마감일 오름차순으로 정렬합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "400", description = "지원하지 않는 정렬 옵션 또는 잘못된 필터 값"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
    )
    @GetMapping("/api/jobs")
    fun queryJobPostings(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) position: String?,
        @RequestParam(required = false) employmentType: EmploymentType?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) companyTypes: List<CompanyType>?,
        @RequestParam(required = false) source: JobPostingSource?,
    ): List<JobPostingSummaryResponse> = queryJobPostingsService.execute(q, position, employmentType, sort, companyTypes, source)

    @Operation(
        summary = "채용 공고 상세",
        description =
            "채용 공고 상세 정보를 조회합니다. 포지션 목록(id, name)과 첨부파일 목록(id, fileName)을 함께 반환합니다. " +
                "company는 연결된 기업 정보(id, introduction, homepageUrl)이며 연결된 기업이 없으면 null입니다. " +
                "외부 공고(source=EXTERNAL)는 서비스 안에서 지원할 수 없으므로 externalUrl로 이동하고, " +
                "sourcePlatform(출처)과 collectedAt(수집일)을 표시합니다. 교내 공고는 세 값이 모두 null입니다. " +
                "관리자가 숨긴 외부 공고는 관리자만 조회할 수 있고, 학생에게는 404를 반환합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "공고를 찾을 수 없거나 숨긴 공고"),
    )
    @GetMapping("/api/jobs/{jobId}")
    fun queryJobPosting(
        @AuthenticationPrincipal user: OAuth2User,
        @PathVariable jobId: Long,
    ): JobPostingDetailResponse = queryJobPostingService.execute(user, jobId)

    @Operation(summary = "공고 첨부파일 다운로드", description = "채용 공고에 첨부된 파일을 다운로드합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "다운로드 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "첨부파일을 찾을 수 없음"),
    )
    @GetMapping("/api/jobs/{jobId}/attachments/{fileId}")
    fun downloadAttachment(
        @PathVariable jobId: Long,
        @PathVariable fileId: Long,
    ): ResponseEntity<Resource> = FileDownloadResponses.of(queryAttachmentService.execute(jobId, fileId))

    @Operation(
        summary = "관리자 공고 목록",
        description = "상태와 무관하게 전체 채용 공고 목록을 회사명으로 검색하여 조회합니다. 공고별 지원자 수를 함께 반환합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/api/admin/jobs")
    fun queryAdminJobPostings(
        @RequestParam(required = false) q: String?,
    ): List<AdminJobPostingResponse> = queryAdminJobPostingsService.execute(q)

    @Operation(
        summary = "공고 등록",
        description =
            "채용 공고와 포지션, 첨부파일(최대 5개, PDF/HWP/HWPX/이미지)을 등록합니다. " +
                "companyType을 생략하면 GENERAL로 등록합니다. source를 생략하면 교내 공고(INTERNAL)로 등록하며, " +
                "외부 공고(EXTERNAL)는 sourcePlatform과 externalUrl(http(s), 최대 500자)이 필수입니다. " +
                "교내 공고로 등록하면 sourcePlatform과 externalUrl은 저장하지 않습니다. " +
                "companyId를 보내면 등록된 기업과 연결하고, 기업명과 유형은 요청 값 대신 기업 정보를 따릅니다. " +
                "companyId를 보내면 companyName은 생략할 수 있고, 둘 다 없으면 400을 반환합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락(기업 미선택 포함), 외부 공고 플랫폼·원문 링크 누락 또는 지원하지 않는 첨부파일 형식"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "사용자 또는 기업을 찾을 수 없음"),
        ApiResponse(responseCode = "413", description = "첨부파일 개수·용량 초과"),
    )
    @PostMapping(value = ["/api/admin/jobs"], consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun createJobPosting(
        @AuthenticationPrincipal admin: OAuth2User,
        @RequestParam(required = false) companyName: String?,
        @RequestParam(required = false) companyType: CompanyType?,
        @RequestParam description: String,
        @RequestParam employmentType: EmploymentType,
        @RequestParam recruitStart: LocalDate,
        @RequestParam recruitEnd: LocalDate,
        @RequestParam positionNames: List<String>,
        @RequestParam(required = false) attachments: List<MultipartFile>?,
        @RequestParam(required = false) source: JobPostingSource?,
        @RequestParam(required = false) sourcePlatform: ExternalPlatform?,
        @RequestParam(required = false) externalUrl: String?,
        @RequestParam(required = false) companyId: Long?,
    ): JobPostingDetailResponse =
        createJobPostingService.execute(
            admin,
            companyName,
            companyType,
            description,
            employmentType,
            recruitStart,
            recruitEnd,
            positionNames,
            attachments,
            source,
            sourcePlatform,
            externalUrl,
            companyId,
        )

    @Operation(
        summary = "공고 수정",
        description =
            "채용 공고 정보를 수정합니다. companyType을 생략하면 기존 기업 유형을 유지합니다. " +
                "source를 생략하면 출처 정보(sourcePlatform, externalUrl 포함)를 유지하고, " +
                "source를 보내면 등록과 같은 규칙으로 출처 정보를 교체합니다. " +
                "companyId를 생략하면 기존 기업 연결을 유지하고, 기업이 연결된 공고의 기업명과 유형은 요청 값 대신 기업 정보를 따릅니다. " +
                "기업이 연결된 공고는 companyName이나 companyType만 보내면 바뀌지 않으므로, 기업을 바꾸려면 companyId를 보내야 합니다. " +
                "companyName을 생략하면 기존 기업명을 유지합니다. " +
                "positionNames를 보내면 포지션 목록을 동기화하고(신규 추가/미포함분 삭제), " +
                "지원자가 있는 포지션은 삭제하지 않고 409를 반환합니다. " +
                "첨부파일은 retainedAttachmentIds(유지할 기존 첨부파일 id 목록)와 attachments(새로 추가할 파일)로 수정합니다. " +
                "둘 다 안 보내면: 변경 없음. retainedAttachmentIds만 보내면: 그 목록에 없는 기존 파일 삭제(추가 없음). " +
                "attachments만 보내면(retainedAttachmentIds 생략): 기존 파일은 그대로 유지하고 새 파일만 추가. " +
                "retainedAttachmentIds와 attachments를 함께 보내면: 목록에 없는 기존 파일은 삭제하고 새 파일 추가. " +
                "retainedAttachmentIds=[](빈 배열)을 보내면: 기존 파일 전부 삭제. 유지+추가 합계가 5개를 넘으면 413을 반환합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "외부 공고 플랫폼·원문 링크 누락 또는 지원하지 않는 첨부파일 형식"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "공고 또는 기업을 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "지원자가 있는 포지션을 삭제하려 함"),
        ApiResponse(responseCode = "413", description = "첨부파일 개수·용량 초과"),
    )
    @PatchMapping(value = ["/api/admin/jobs/{jobId}"], consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun modifyJobPosting(
        @PathVariable jobId: Long,
        @RequestParam(required = false) companyName: String?,
        @RequestParam(required = false) companyType: CompanyType?,
        @RequestParam description: String,
        @RequestParam employmentType: EmploymentType,
        @RequestParam recruitStart: LocalDate,
        @RequestParam recruitEnd: LocalDate,
        @RequestParam(required = false) positionNames: List<String>?,
        @RequestParam(required = false) retainedAttachmentIds: List<Long>?,
        @RequestParam(required = false) attachments: List<MultipartFile>?,
        @RequestParam(required = false) source: JobPostingSource?,
        @RequestParam(required = false) sourcePlatform: ExternalPlatform?,
        @RequestParam(required = false) externalUrl: String?,
        @RequestParam(required = false) companyId: Long?,
    ): JobPostingDetailResponse =
        modifyJobPostingService.execute(
            jobId,
            companyName,
            companyType,
            description,
            employmentType,
            recruitStart,
            recruitEnd,
            positionNames,
            retainedAttachmentIds,
            attachments,
            source,
            sourcePlatform,
            externalUrl,
            companyId,
        )

    @Operation(summary = "공고 상태 변경", description = "채용 공고의 모집 상태를 변경합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "변경 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "공고를 찾을 수 없음"),
    )
    @PatchMapping("/api/admin/jobs/{jobId}/status")
    fun modifyJobPostingStatus(
        @PathVariable jobId: Long,
        @RequestBody request: JobPostingStatusRequest,
    ): JobPostingDetailResponse = modifyJobPostingStatusService.execute(jobId, request.status)

    data class JobPostingStatusRequest(
        val status: JobPostingStatus?,
    )
}
