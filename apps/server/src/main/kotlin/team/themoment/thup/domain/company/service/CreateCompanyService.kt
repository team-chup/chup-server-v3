package team.themoment.thup.domain.company.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.company.util.CompanyInputValidator

@Service
class CreateCompanyService(
    private val companyRepository: CompanyRepository,
) {
    @Transactional
    fun execute(
        name: String?,
        type: CompanyType?,
        introduction: String?,
        homepageUrl: String?,
    ): CompanyResponse {
        val input = CompanyInputValidator.validate(name, type, introduction, homepageUrl)
        if (companyRepository.existsByName(input.name)) {
            throw ExpectedException("이미 등록된 기업입니다.", HttpStatus.CONFLICT)
        }

        val saved =
            companyRepository.save(
                CompanyJpaEntity(
                    name = input.name,
                    type = input.type,
                    introduction = input.introduction,
                    homepageUrl = input.homepageUrl,
                ),
            )
        return CompanyResponse.from(saved)
    }
}
