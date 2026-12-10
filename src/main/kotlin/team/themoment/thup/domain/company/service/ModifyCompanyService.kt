package team.themoment.thup.domain.company.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.company.util.CompanyInputValidator
import team.themoment.thup.domain.job.repository.JobPostingRepository
import java.time.LocalDate

@Service
class ModifyCompanyService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
) {
    @Transactional
    fun execute(
        companyId: Long,
        name: String?,
        type: CompanyType?,
        introduction: String?,
        homepageUrl: String?,
        mouStart: LocalDate?,
        mouEnd: LocalDate?,
    ): CompanyResponse {
        val company =
            companyRepository.findByIdForUpdate(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val newType = type ?: company.type
        // MOU가 아닌 유형으로 바꾸면 기존 협약 기간은 이어받지 않고 지운다
        val keepsMouPeriod = newType == CompanyType.MOU

        // 생략한 값은 유지하고, 빈 문자열을 보내면 지운다
        val input =
            CompanyInputValidator.validate(
                name ?: company.name,
                newType,
                introduction ?: company.introduction,
                homepageUrl ?: company.homepageUrl,
                mouStart ?: company.mouStart.takeIf { keepsMouPeriod },
                mouEnd ?: company.mouEnd.takeIf { keepsMouPeriod },
            )
        if (companyRepository.existsByNameAndIdNot(input.name, companyId)) {
            throw ExpectedException("이미 등록된 기업입니다.", HttpStatus.CONFLICT)
        }
        company.update(input.name, input.type, input.introduction, input.homepageUrl, input.mouStart, input.mouEnd)
        try {
            companyRepository.saveAndFlush(company)
        } catch (e: DataIntegrityViolationException) {
            // 같은 이름이 동시에 저장되면 위 중복 확인을 통과하고 DB 유니크 제약에서 걸린다
            throw ExpectedException("이미 등록된 기업입니다.", HttpStatus.CONFLICT)
        }

        // 공고는 목록 검색·필터용으로 기업명과 유형을 복사해 두므로 함께 맞춘다
        jobPostingRepository.findAllByCompanyId(companyId).forEach { it.linkCompany(company) }
        // 기업명을 바꿔 아직 연결되지 않은 공고와 이름이 같아지면 기업을 등록할 때처럼 연결한다
        jobPostingRepository.findAllByCompanyIsNullAndCompanyName(company.name).forEach { it.linkCompany(company) }

        return CompanyResponse.from(company)
    }
}
