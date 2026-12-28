package team.themoment.thup.domain.company.dto

import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.entity.constant.MouStatus
import team.themoment.thup.domain.company.util.CompanyLogoUrl
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminCompanyResponse(
    val id: Long?,
    val name: String,
    val type: CompanyType,
    val introduction: String?,
    val homepageUrl: String?,
    val mouStart: LocalDate?,
    val mouEnd: LocalDate?,
    // MOU 만료일이 없으면 null
    val mouStatus: MouStatus?,
    val logoUrl: String?,
    // 연결된 전체 공고 수(모집중·마감, 교내·외부 포함). 0이어야 기업을 삭제할 수 있다
    val jobCount: Long,
    val createdAt: LocalDateTime?,
) {
    companion object {
        fun of(
            company: CompanyJpaEntity,
            jobCount: Long,
            today: LocalDate,
        ): AdminCompanyResponse =
            AdminCompanyResponse(
                id = company.id,
                name = company.name,
                type = company.type,
                introduction = company.introduction,
                homepageUrl = company.homepageUrl,
                mouStart = company.mouStart,
                mouEnd = company.mouEnd,
                mouStatus = company.mouStatusAt(today),
                logoUrl = CompanyLogoUrl.of(company),
                jobCount = jobCount,
                createdAt = company.createdAt,
            )
    }
}
