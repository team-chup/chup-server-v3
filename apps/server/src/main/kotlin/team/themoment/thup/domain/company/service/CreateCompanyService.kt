package team.themoment.thup.domain.company.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.company.util.CompanyInputValidator
import team.themoment.thup.domain.job.repository.JobPostingRepository
import java.time.LocalDate

@Service
class CreateCompanyService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
) {
    @Transactional
    fun execute(
        name: String?,
        type: CompanyType?,
        introduction: String?,
        homepageUrl: String?,
        mouStart: LocalDate?,
        mouEnd: LocalDate?,
    ): CompanyResponse {
        val input = CompanyInputValidator.validate(name, type, introduction, homepageUrl, mouStart, mouEnd)
        if (companyRepository.existsByName(input.name)) {
            throw ExpectedException("이미 등록된 기업입니다.", HttpStatus.CONFLICT)
        }

        val saved =
            try {
                companyRepository.saveAndFlush(
                    CompanyJpaEntity(
                        name = input.name,
                        type = input.type,
                        introduction = input.introduction,
                        homepageUrl = input.homepageUrl,
                        mouStart = input.mouStart,
                        mouEnd = input.mouEnd,
                    ),
                )
            } catch (e: DataIntegrityViolationException) {
                // 같은 이름이 동시에 등록되면 위 중복 확인을 통과하고 DB 유니크 제약에서 걸린다
                throw ExpectedException("이미 등록된 기업입니다.", HttpStatus.CONFLICT)
            }

        // 기업을 등록하기 전에 같은 기업명으로 올린 공고를 이 기업의 공고로 연결한다
        jobPostingRepository.findAllByCompanyIsNullAndCompanyName(saved.name).forEach { it.linkCompany(saved) }

        return CompanyResponse.from(saved)
    }
}
