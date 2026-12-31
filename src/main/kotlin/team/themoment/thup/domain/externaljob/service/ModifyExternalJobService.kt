package team.themoment.thup.domain.externaljob.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.externaljob.dto.ExternalJobResponse
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.repository.JobPostingRepository

@Service
class ModifyExternalJobService(
    private val jobPostingRepository: JobPostingRepository,
    private val companyRepository: CompanyRepository,
) {
    @Transactional
    fun changeVisibility(
        jobId: Long,
        visible: Boolean?,
    ): ExternalJobResponse {
        if (visible == null) {
            throw ExpectedException("노출 여부를 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val jobPosting = findExternalJob(jobId)
        jobPosting.changeVisibility(visible)
        return ExternalJobResponse.from(jobPosting)
    }

    @Transactional
    fun changeCompany(
        jobId: Long,
        companyId: Long?,
    ): ExternalJobResponse {
        if (companyId == null) {
            throw ExpectedException("기업을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val jobPosting = findExternalJob(jobId)
        val company =
            companyRepository.findByIdOrNull(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        jobPosting.linkCompany(company)
        return ExternalJobResponse.from(jobPosting)
    }

    private fun findExternalJob(jobId: Long): JobPostingJpaEntity =
        jobPostingRepository.findByIdOrNull(jobId)?.takeIf { it.isExternal }
            ?: throw ExpectedException("외부 공고를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
}
