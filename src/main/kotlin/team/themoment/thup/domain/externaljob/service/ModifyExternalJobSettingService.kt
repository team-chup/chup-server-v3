package team.themoment.thup.domain.externaljob.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.dto.ExternalJobSettingRequest
import team.themoment.thup.domain.externaljob.dto.ExternalJobSettingResponse
import team.themoment.thup.domain.externaljob.entity.ExternalJobSettingJpaEntity
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.security.userId

@Service
class ModifyExternalJobSettingService(
    private val settingRepository: ExternalJobSettingRepository,
    private val userRepository: UserRepository,
    private val clients: ExternalJobClients,
) {
    /** 생략한 값은 기존 값을 유지하고, 빈 목록을 보내면 조건을 지운다. */
    @Transactional
    fun execute(
        admin: OAuth2User,
        platform: ExternalPlatform,
        request: ExternalJobSettingRequest,
    ): ExternalJobSettingResponse {
        if (platform == ExternalPlatform.ETC) {
            throw badRequest("수집을 지원하지 않는 플랫폼입니다.")
        }
        val user =
            userRepository.findByIdOrNull(admin.userId)
                ?: throw ExpectedException("사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        val setting =
            settingRepository.findByPlatformForUpdate(platform)
                ?: ExternalJobSettingJpaEntity(platform = platform, updatedBy = user)

        val enabled = request.enabled ?: setting.enabled
        val keywords = request.keywords?.let(::validateKeywords) ?: setting.keywords
        val jobCodes = request.jobCodes?.let { validateCodes(it, "직무 코드") } ?: setting.jobCodes
        val regionCodes = request.regionCodes?.let { validateCodes(it, "지역 코드") } ?: setting.regionCodes
        val intervalHours = request.intervalHours ?: setting.intervalHours
        if (intervalHours !in MIN_INTERVAL_HOURS..MAX_INTERVAL_HOURS) {
            throw badRequest("수집 주기는 $MIN_INTERVAL_HOURS~${MAX_INTERVAL_HOURS}시간이어야 합니다.")
        }

        val available = clients.findAvailable(platform) != null
        if (enabled) {
            // 이미 켜 둔 플랫폼은 연동이 끊겨도 끄거나 다른 조건을 고칠 수 있어야 하므로 새로 켤 때만 막는다
            if (!setting.enabled && !available) {
                throw ExpectedException("연동이 준비되지 않은 플랫폼은 수집을 켤 수 없습니다.", HttpStatus.CONFLICT)
            }
            // 조건이 없으면 학교와 무관한 최신 공고가 그대로 쌓인다
            if (keywords.isEmpty() && jobCodes.isEmpty()) {
                throw badRequest("수집을 켜려면 키워드나 직무 코드를 하나 이상 입력해야 합니다.")
            }
        }

        setting.update(
            updatedBy = user,
            enabled = enabled,
            keywords = keywords,
            jobCodes = jobCodes,
            regionCodes = regionCodes,
            entryLevel = request.entryLevel ?: setting.entryLevel,
            intern = request.intern ?: setting.intern,
            intervalHours = intervalHours,
            notifyDiscord = request.notifyDiscord ?: setting.notifyDiscord,
        )
        val saved =
            try {
                settingRepository.saveAndFlush(setting)
            } catch (e: DataIntegrityViolationException) {
                // 첫 설정을 동시에 저장하면 유니크 제약에서 걸린다
                throw ExpectedException("다른 관리자가 설정을 저장했습니다. 다시 시도해 주세요.", HttpStatus.CONFLICT)
            }
        return ExternalJobSettingResponse.of(platform, available, saved)
    }

    private fun validateKeywords(values: List<String>): List<String> {
        val keywords = values.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (keywords.size > MAX_CONDITIONS || keywords.any { it.length > MAX_KEYWORD_LENGTH || ',' in it }) {
            throw badRequest("키워드는 쉼표 없이 ${MAX_KEYWORD_LENGTH}자 이하로 최대 ${MAX_CONDITIONS}개까지 입력할 수 있습니다.")
        }
        return keywords
    }

    private fun validateCodes(
        values: List<String>,
        label: String,
    ): List<String> {
        val codes = values.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (codes.size > MAX_CONDITIONS || codes.any { !CODE.matches(it) }) {
            throw badRequest("${label}는 숫자로 최대 ${MAX_CONDITIONS}개까지 입력할 수 있습니다.")
        }
        return codes
    }

    private fun badRequest(message: String) = ExpectedException(message, HttpStatus.BAD_REQUEST)

    companion object {
        // 플랫폼의 일일 호출 한도(사람인 500회)를 넘지 않도록 주기와 조건 수를 제한한다
        private const val MIN_INTERVAL_HOURS = 6
        private const val MAX_INTERVAL_HOURS = 168
        private const val MAX_CONDITIONS = 10
        private const val MAX_KEYWORD_LENGTH = 50
        private val CODE = Regex("\\d{1,10}")
    }
}
