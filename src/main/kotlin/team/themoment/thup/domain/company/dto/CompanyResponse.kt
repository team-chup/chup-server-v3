package team.themoment.thup.domain.company.dto

import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.util.CompanyLogoUrl
import java.time.LocalDateTime

data class CompanyResponse(
    val id: Long?,
    val name: String,
    val type: CompanyType,
    val introduction: String?,
    val homepageUrl: String?,
    val logoUrl: String?,
    val createdAt: LocalDateTime?,
) {
    companion object {
        fun from(company: CompanyJpaEntity): CompanyResponse =
            CompanyResponse(
                id = company.id,
                name = company.name,
                type = company.type,
                introduction = company.introduction,
                homepageUrl = company.homepageUrl,
                logoUrl = CompanyLogoUrl.of(company),
                createdAt = company.createdAt,
            )
    }
}
