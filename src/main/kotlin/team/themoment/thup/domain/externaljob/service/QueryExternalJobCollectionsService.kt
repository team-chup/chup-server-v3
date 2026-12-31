package team.themoment.thup.domain.externaljob.service

import org.springframework.data.domain.Limit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.externaljob.dto.ExternalJobCollectionResponse
import team.themoment.thup.domain.externaljob.repository.ExternalJobCollectionRepository
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform

@Service
class QueryExternalJobCollectionsService(
    private val collectionRepository: ExternalJobCollectionRepository,
) {
    @Transactional(readOnly = true)
    fun execute(platform: ExternalPlatform?): List<ExternalJobCollectionResponse> {
        val limit = Limit.of(HISTORY_LIMIT)
        val collections =
            if (platform == null) {
                collectionRepository.findAllByOrderByIdDesc(limit)
            } else {
                collectionRepository.findAllByPlatformOrderByIdDesc(platform, limit)
            }
        return collections.map(ExternalJobCollectionResponse::from)
    }

    companion object {
        private const val HISTORY_LIMIT = 50
    }
}
