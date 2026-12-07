package team.themoment.thup.domain.company.controller

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.service.CreateCompanyService
import team.themoment.thup.domain.company.service.ModifyCompanyService
import team.themoment.thup.domain.company.service.QueryAdminCompaniesService

@RestController
@Tag(name = "Company", description = "기업 API")
class CompanyController(
    private val queryAdminCompaniesService: QueryAdminCompaniesService,
    private val createCompanyService: CreateCompanyService,
    private val modifyCompanyService: ModifyCompanyService,
) {
    @Operation(
        summary = "기업 목록(관리자)",
        description = "등록된 기업을 기업명 순으로 조회합니다. q를 보내면 기업명으로 검색합니다. 공고 등록·수정에 쓸 companyId를 고를 때 사용합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "조회 성공"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
    )
    @GetMapping("/api/admin/companies")
    fun queryAdminCompanies(
        @RequestParam(required = false) q: String?,
    ): List<CompanyResponse> = queryAdminCompaniesService.execute(q)

    @Operation(
        summary = "기업 등록",
        description =
            "기업 정보를 등록합니다. name(최대 100자, 중복 불가)과 type은 필수이고, " +
                "introduction(최대 2000자)과 homepageUrl(http(s), 최대 500자)은 선택입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "등록 성공"),
        ApiResponse(responseCode = "400", description = "필수값 누락, 길이 초과 또는 잘못된 홈페이지 주소"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "409", description = "이미 등록된 기업명"),
    )
    @PostMapping("/api/admin/companies")
    fun createCompany(
        @RequestBody request: CompanyRequest,
    ): CompanyResponse = createCompanyService.execute(request.name, request.type, request.introduction, request.homepageUrl)

    @Operation(
        summary = "기업 수정",
        description =
            "기업 정보를 수정합니다. 생략한 값은 유지하며, introduction과 homepageUrl은 빈 문자열을 보내면 지웁니다. " +
                "기업명과 유형을 바꾸면 이 기업에 연결된 공고에도 반영합니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "수정 성공"),
        ApiResponse(responseCode = "400", description = "빈 기업명, 길이 초과 또는 잘못된 홈페이지 주소"),
        ApiResponse(responseCode = "401", description = "인증되지 않은 사용자"),
        ApiResponse(responseCode = "403", description = "권한 없음"),
        ApiResponse(responseCode = "404", description = "기업을 찾을 수 없음"),
        ApiResponse(responseCode = "409", description = "이미 등록된 기업명"),
    )
    @PatchMapping("/api/admin/companies/{companyId}")
    fun modifyCompany(
        @PathVariable companyId: Long,
        @RequestBody request: CompanyRequest,
    ): CompanyResponse = modifyCompanyService.execute(companyId, request.name, request.type, request.introduction, request.homepageUrl)

    data class CompanyRequest(
        val name: String?,
        val type: CompanyType?,
        val introduction: String?,
        val homepageUrl: String?,
    )
}
