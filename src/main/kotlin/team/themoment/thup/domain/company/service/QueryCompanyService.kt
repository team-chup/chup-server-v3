package team.themoment.thup.domain.company.service

import org.springframework.data.domain.Limit
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyDetailResponse
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.dto.JobPostingSummaryResponse
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository

@Service
class QueryCompanyService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
    private val jobPositionRepository: JobPositionRepository,
) {
    @Transactional(readOnly = true)
    fun execute(companyId: Long): CompanyDetailResponse {
        val company =
            companyRepository.findByIdOrNull(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        // 모집중은 마감이 가까운 공고부터 전부, 마감은 계속 쌓이므로 마감일이 최근인 공고부터 일부만 보여준다
        val recruiting =
            jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndAscIdAsc(
                companyId,
                JobPostingStatus.RECRUITING,
            )
        val closed =
            jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndDescIdDesc(
                companyId,
                JobPostingStatus.CLOSED,
                Limit.of(CLOSED_JOB_LIMIT),
            )
        val closedJobCount = jobPostingRepository.countByCompanyIdAndStatusAndVisibleTrue(companyId, JobPostingStatus.CLOSED)

        val positionsByJobId =
            jobPositionRepository
                .findAllByJobPostingIdIn((recruiting + closed).map { it.id!! })
                .groupBy { it.jobPosting.id }

        return CompanyDetailResponse.of(
            company = company,
            recruitingJobs = recruiting.map { JobPostingSummaryResponse.of(it, positionsByJobId[it.id].orEmpty()) },
            closedJobs = closed.map { JobPostingSummaryResponse.of(it, positionsByJobId[it.id].orEmpty()) },
            closedJobCount = closedJobCount,
        )
    }

    companion object {
        private const val CLOSED_JOB_LIMIT = 10
    }
}
