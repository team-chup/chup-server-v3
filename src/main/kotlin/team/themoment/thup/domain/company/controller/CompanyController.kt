package team.themoment.thup.domain.company.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.AdminCompanyResponse
import team.themoment.thup.domain.company.dto.CompanyDetailResponse
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.dto.CompanySummaryResponse
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.service.CreateCompanyService
import team.themoment.thup.domain.company.service.DeleteCompanyLogoService
import team.themoment.thup.domain.company.service.DeleteCompanyService
import team.themoment.thup.domain.company.service.ModifyCompanyLogoService
import team.themoment.thup.domain.company.service.ModifyCompanyService
import team.themoment.thup.domain.company.service.QueryAdminCompaniesService
import team.themoment.thup.domain.company.service.QueryCompaniesService
import team.themoment.thup.domain.company.service.QueryCompanyLogoService
import team.themoment.thup.domain.company.service.QueryCompanyService
import java.time.Duration
import java.time.LocalDate

@RestController
@Tag(name = "Company", description = "기업 API")
class CompanyController(
    private val queryCompaniesService: QueryCompaniesService,
    private val queryCompanyService: QueryCompanyService,
    private val queryCompanyLogoService: QueryCompanyLogoService,
    private val queryAdminCompaniesService: QueryAdminCompaniesService,
    private val createCompanyService: CreateCompanyService,
    private val modifyCompanyService: ModifyCompanyService,
    private val deleteCompanyService: DeleteCompanyService,
    private val modifyCompanyLogoService: ModifyCompanyLogoService,
    private val deleteCompanyLogoService: DeleteCompanyLogoService,
) {
    @Operation(
        summary = "기업 목록",
        description =
            "등록된 기업을 기업명 순으로 조회합니다. type을 생략하면 전체, 보내면 해당 유형의 기업만 조회하고, q를 보내면 기업명으로 검색합니다. " +
                "recruitingJobCount는 이 기업에 연결된 모집중 공고 수(교내·외부 포함)입니다. " +
                "logoUrl은 로고 조회 API 경로이며 로고가 없으면 null입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "400", description = "잘못된 기업 유형"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
    )
    @GetMapping("/api/companies")
    fun queryCompanies(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) type: CompanyType?,
    ): List<CompanySummaryResponse> = queryCompaniesService.execute(q, type)

    @Operation(
        summary = "기업 상세",
        description =
            "기업 정보와 이 기업에 연결된 공고(교내·외부 포함)를 조회합니다. " +
                "recruitingJobs는 모집중 공고를 마감이 가까운 순으로 모두 반환합니다. " +
                "closedJobs는 마감된 공고를 마감일이 최근인 순으로 최대 10개만 반환하고, 전체 개수는 closedJobCount로 반환합니다. " +
                "mouStart와 mouEnd는 MOU 협약 기간이며, MOU 기업이 아니거나 입력하지 않았으면 null입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "기업을 찾을 수 없음"),
    )
    @GetMapping("/api/companies/{companyId}")
    fun queryCompany(
        @PathVariable companyId: Long,
    ): CompanyDetailResponse = queryCompanyService.execute(companyId)

    @Operation(
        summary = "기업 로고 조회",
        description = "기업 로고 이미지를 반환합니다. 목록의 logoUrl을 그대로 사용하면 로고가 바뀔 때 주소도 바뀌어 캐시된 이전 이미지가 보이지 않습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "404", description = "기업 또는 로고를 찾을 수 없음"),
    )
    @GetMapping("/api/companies/{companyId}/logo")
    fun queryCompanyLogo(
        @PathVariable companyId: Long,
    ): ResponseEntity<Resource> {
        // 이미지 응답이라 공통 응답으로 감싸지 않는 경로(not-wrapping-urls)다.
        // 여기서 예외를 그대로 던지면 HTTP 상태가 200으로 나가므로 직접 상태를 지정한다
        val logo =
            try {
                queryCompanyLogoService.execute(companyId)
            } catch (e: ExpectedException) {
                return ResponseEntity.status(e.statusCode).build()
            }
        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate())
            .contentType(logo.mediaType)
            .body(logo.resource)
    }

    @Operation(
        summary = "기업 목록(관리자)",
        description =
            "등록된 기업을 기업명 순으로 조회합니다. type을 생략하면 전체, 보내면 해당 유형의 기업만 조회하고, q를 보내면 기업명으로 검색합니다. " +
                "기업 관리 화면과 공고 등록·수정에 쓸 companyId를 고를 때 사용합니다. " +
                "jobCount는 이 기업에 연결된 전체 공고 수(모집중·마감, 교내·외부 포함)이며, 0인 기업만 삭제할 수 있습니다. " +
                "mouStatus는 한국 날짜 기준 MOU 만료 상태입니다. 만료일이 60일 넘게 남았으면 ACTIVE, " +
                "60일 이하로 남았으면(만료일 당일 포함) EXPIRING_SOON, 지났으면 EXPIRED이고, 만료일이 없으면 null입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "400", description = "잘못된 기업 유형"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/api/admin/companies")
    fun queryAdminCompanies(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) type: CompanyType?,
    ): List<AdminCompanyResponse> = queryAdminCompaniesService.execute(q, type)

    @Operation(
        summary = "기업 등록",
        description =
            "기업 정보를 등록합니다. name(최대 100자, 중복 불가)과 type은 필수이고, " +
                "introduction(최대 2000자)과 homepageUrl(http(s), 최대 500자)은 선택입니다. " +
                "협약 기간 mouStart와 mouEnd(yyyy-MM-dd)는 type이 MOU이면 필수이고, 다른 유형이면 보낼 수 없습니다. " +
                "공고 화면에서 기업을 간단 등록할 때도 같은 규칙을 적용합니다. " +
                "기업이 연결되지 않은 공고 중 기업명이 같은 공고는 이 기업에 자동으로 연결하고, 공고의 기업 유형도 기업 정보를 따릅니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락(MOU 기업의 협약 기간 포함), 길이 초과, 잘못된 홈페이지 주소 또는 협약 기간"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "409", description = "이미 등록된 기업명"),
    )
    @PostMapping("/api/admin/companies")
    fun createCompany(
        @RequestBody request: CompanyRequest,
    ): CompanyResponse =
        createCompanyService.execute(
            request.name,
            request.type,
            request.introduction,
            request.homepageUrl,
            request.mouStart,
            request.mouEnd,
        )

    @Operation(
        summary = "기업 수정",
        description =
            "기업 정보를 수정합니다. 생략한 값은 유지하며, introduction과 homepageUrl은 빈 문자열을 보내면 지웁니다. " +
                "협약 기간(mouStart, mouEnd)은 MOU 기업만 바꿀 수 있고, MOU가 아닌 유형으로 바꾸면 지웁니다. " +
                "MOU 유형으로 바꾸거나 협약 기간이 비어 있는 MOU 기업을 수정할 때는 협약 기간을 함께 보내야 합니다. " +
                "기업명과 유형을 바꾸면 이 기업에 연결된 공고에도 반영합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "빈 기업명, MOU 기업의 협약 기간 누락, 길이 초과, 잘못된 홈페이지 주소 또는 협약 기간"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "기업을 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "이미 등록된 기업명"),
    )
    @PatchMapping("/api/admin/companies/{companyId}")
    fun modifyCompany(
        @PathVariable companyId: Long,
        @RequestBody request: CompanyRequest,
    ): CompanyResponse =
        modifyCompanyService.execute(
            companyId,
            request.name,
            request.type,
            request.introduction,
            request.homepageUrl,
            request.mouStart,
            request.mouEnd,
        )

    @Operation(
        summary = "기업 삭제",
        description = "기업과 로고를 삭제합니다. 마감된 공고를 포함해 연결된 공고가 하나라도 있으면 삭제할 수 없습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "삭제 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "기업을 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "공고가 연결된 기업"),
    )
    @DeleteMapping("/api/admin/companies/{companyId}")
    fun deleteCompany(
        @PathVariable companyId: Long,
    ) = deleteCompanyService.execute(companyId)

    @Operation(
        summary = "기업 로고 등록·교체",
        description = "기업 로고(PNG/JPG/WebP, 최대 5MB)를 등록합니다. 이미 로고가 있으면 교체합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "지원하지 않는 이미지 형식"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "기업을 찾을 수 없음"),
        ApiResponse(responseCode = "413", description = "로고 용량 초과"),
    )
    @PutMapping(value = ["/api/admin/companies/{companyId}/logo"], consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun modifyCompanyLogo(
        @PathVariable companyId: Long,
        @RequestParam file: MultipartFile,
    ): CompanyResponse = modifyCompanyLogoService.execute(companyId, file)

    @Operation(summary = "기업 로고 삭제", description = "기업 로고를 삭제합니다. 로고가 없어도 성공으로 처리합니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "삭제 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "기업을 찾을 수 없음"),
    )
    @DeleteMapping("/api/admin/companies/{companyId}/logo")
    fun deleteCompanyLogo(
        @PathVariable companyId: Long,
    ): CompanyResponse = deleteCompanyLogoService.execute(companyId)

    data class CompanyRequest(
        val name: String?,
        val type: CompanyType?,
        val introduction: String?,
        val homepageUrl: String?,
        val mouStart: LocalDate?,
        val mouEnd: LocalDate?,
    )
}
