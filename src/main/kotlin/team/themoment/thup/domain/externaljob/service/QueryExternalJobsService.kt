package team.themoment.thup.domain.externaljob.service

import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.externaljob.dto.ExternalJobPageResponse
import team.themoment.thup.domain.externaljob.dto.ExternalJobResponse
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.repository.JobPostingRepository

@Service
class QueryExternalJobsService(
    private val jobPostingRepository: JobPostingRepository,
) {
    @Transactional(readOnly = true)
    fun execute(
        platform: ExternalPlatform?,
        visible: Boolean?,
        page: Int,
        size: Int,
    ): ExternalJobPageResponse {
        if (page < 0 || size !in 1..MAX_SIZE) {
            throw ExpectedException("page는 0 이상, size는 1~${MAX_SIZE}이어야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val result = jobPostingRepository.searchExternal(platform, visible, PageRequest.of(page, size))
        return ExternalJobPageResponse(result.totalElements, result.content.map(ExternalJobResponse::from))
    }

    companion object {
        private const val MAX_SIZE = 100
    }
}
