package team.themoment.thup.domain.externaljob.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import team.themoment.thup.domain.externaljob.dto.ExternalJobCollectionResponse
import team.themoment.thup.domain.externaljob.dto.ExternalJobPageResponse
import team.themoment.thup.domain.externaljob.dto.ExternalJobResponse
import team.themoment.thup.domain.externaljob.dto.ExternalJobSettingRequest
import team.themoment.thup.domain.externaljob.dto.ExternalJobSettingResponse
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.externaljob.service.ModifyExternalJobService
import team.themoment.thup.domain.externaljob.service.ModifyExternalJobSettingService
import team.themoment.thup.domain.externaljob.service.QueryExternalJobCollectionsService
import team.themoment.thup.domain.externaljob.service.QueryExternalJobSettingsService
import team.themoment.thup.domain.externaljob.service.QueryExternalJobsService
import team.themoment.thup.domain.externaljob.service.StartExternalJobCollectionService
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.global.security.userId

@RestController
@RequestMapping("/api/admin/external-jobs")
@Tag(name = "External Job", description = "외부 공고 수집·관리 API(관리자)")
class ExternalJobController(
    private val queryExternalJobsService: QueryExternalJobsService,
    private val modifyExternalJobService: ModifyExternalJobService,
    private val startExternalJobCollectionService: StartExternalJobCollectionService,
    private val queryExternalJobCollectionsService: QueryExternalJobCollectionsService,
    private val queryExternalJobSettingsService: QueryExternalJobSettingsService,
    private val modifyExternalJobSettingService: ModifyExternalJobSettingService,
) {
    @Operation(
        summary = "외부 공고 목록",
        description =
            "외부 공고를 수집일이 최근인 순으로 조회합니다. platform과 visible은 생략하면 전체를 조회합니다. " +
                "page는 0부터 시작하고, size는 최대 100입니다. " +
                "관리자가 직접 등록한 외부 공고도 포함하며, 이 공고는 title이 null입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "400", description = "잘못된 필터 또는 페이지 값"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping
    fun queryExternalJobs(
        @RequestParam(required = false) platform: ExternalPlatform?,
        @RequestParam(required = false) visible: Boolean?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") size: Int,
    ): ExternalJobPageResponse = queryExternalJobsService.execute(platform, visible, page, size)

    @Operation(
        summary = "외부 공고 노출·숨김",
        description = "숨긴 공고는 학생의 공고 목록·상세, 기업 목록·상세, 홈에 나오지 않습니다. 다시 수집해도 노출 여부는 유지됩니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "변경 성공"),
        ApiResponse(responseCode = "400", description = "노출 여부 누락"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "외부 공고를 찾을 수 없음"),
    )
    @PatchMapping("/{jobId}/visibility")
    fun changeVisibility(
        @PathVariable jobId: Long,
        @RequestBody request: VisibilityRequest,
    ): ExternalJobResponse = modifyExternalJobService.changeVisibility(jobId, request.visible)

    @Operation(
        summary = "외부 공고 기업 매칭 수정",
        description = "공고를 등록된 기업과 연결합니다. 기업명과 유형은 기업 정보를 따르고, 다시 수집해도 연결은 유지됩니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "변경 성공"),
        ApiResponse(responseCode = "400", description = "기업 누락"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "외부 공고 또는 기업을 찾을 수 없음"),
    )
    @PatchMapping("/{jobId}/company")
    fun changeCompany(
        @PathVariable jobId: Long,
        @RequestBody request: CompanyRequest,
    ): ExternalJobResponse = modifyExternalJobService.changeCompany(jobId, request.companyId)

    @Operation(
        summary = "외부 공고 수동 수집",
        description =
            "플랫폼 하나의 수집을 바로 시작하고, 끝날 때까지 기다리지 않고 status가 RUNNING인 이력을 반환합니다. " +
                "결과는 수집 이력 API로 확인합니다. 수집이 켜져 있는 플랫폼만 실행할 수 있습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수집 시작"),
        ApiResponse(responseCode = "400", description = "잘못된 플랫폼"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "409", description = "수집이 꺼져 있거나, 연동이 준비되지 않았거나, 이미 수집 중인 플랫폼"),
    )
    @PostMapping("/collections")
    fun startCollection(
        @AuthenticationPrincipal admin: OAuth2User,
        @RequestParam platform: ExternalPlatform,
    ): ExternalJobCollectionResponse = startExternalJobCollectionService.execute(platform, CollectionTrigger.MANUAL, admin.userId)

    @Operation(
        summary = "외부 공고 수집 이력",
        description =
            "최근 수집 이력을 최대 50건 조회합니다. platform을 생략하면 전체 플랫폼을 조회합니다. " +
                "closedCount는 원문이 내려가거나 마감되어 마감 처리한 공고 수입니다. " +
                "status가 FAILED이면 errorMessage에 중단 사유가 있고, 중단되기 전까지 저장한 공고는 남습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/collections")
    fun queryCollections(
        @RequestParam(required = false) platform: ExternalPlatform?,
    ): List<ExternalJobCollectionResponse> = queryExternalJobCollectionsService.execute(platform)

    @Operation(
        summary = "외부 공고 수집 설정 조회",
        description =
            "잡코리아·원티드·사람인의 수집 설정을 조회합니다. " +
                "available이 false이면 연동이 준비되지 않아 수집을 켤 수 없습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/settings")
    fun querySettings(): List<ExternalJobSettingResponse> = queryExternalJobSettingsService.execute()

    @Operation(
        summary = "외부 공고 수집 설정 수정",
        description =
            "생략한 값은 유지하고, 빈 배열을 보내면 해당 조건을 지웁니다. 수집을 켜려면 키워드나 직무 코드가 하나 이상 필요합니다. " +
                "keywords(최대 10개, 각 50자)는 하나라도 맞으면 수집하고, 직무·지역 조건은 함께(AND) 적용합니다. " +
                "jobCodes와 regionCodes(각 최대 10개)는 플랫폼의 코드이며, " +
                "사람인은 상위 직무 코드(예: IT개발·데이터 2)와 1차 지역 코드(예: 서울 101000)를 씁니다. " +
                "entryLevel은 신입이 지원할 수 있는 공고, intern은 인턴 공고만 수집하고, 둘 다 켜면 하나에만 해당해도 수집합니다. " +
                "intervalHours는 6~168입니다. notifyDiscord를 켜면 새 공고를 수집했을 때 건수를 디스코드로 한 번 알립니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "잘못된 설정 값 또는 지원하지 않는 플랫폼"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "사용자를 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "연동이 준비되지 않은 플랫폼을 켜려 함"),
    )
    @PatchMapping("/settings/{platform}")
    fun modifySetting(
        @AuthenticationPrincipal admin: OAuth2User,
        @PathVariable platform: ExternalPlatform,
        @RequestBody request: ExternalJobSettingRequest,
    ): ExternalJobSettingResponse = modifyExternalJobSettingService.execute(admin, platform, request)

    data class VisibilityRequest(
        val visible: Boolean? = null,
    )

    data class CompanyRequest(
        val companyId: Long? = null,
    )
}
