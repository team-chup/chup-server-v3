package team.themoment.thup.domain.externaljob.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.dto.ExternalJobSettingResponse
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform

@Service
class QueryExternalJobSettingsService(
    private val settingRepository: ExternalJobSettingRepository,
    private val clients: ExternalJobClients,
) {
    @Transactional(readOnly = true)
    fun execute(): List<ExternalJobSettingResponse> {
        val settingByPlatform = settingRepository.findAll().associateBy { it.platform }
        return ExternalPlatform.entries
            .filter { it != ExternalPlatform.ETC }
            .map { ExternalJobSettingResponse.of(it, clients.findAvailable(it) != null, settingByPlatform[it]) }
    }
}
