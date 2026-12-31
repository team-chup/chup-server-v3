package team.themoment.thup.domain.externaljob.dto

data class ExternalJobSettingRequest(
    val enabled: Boolean? = null,
    val keywords: List<String>? = null,
    val jobCodes: List<String>? = null,
    val regionCodes: List<String>? = null,
    val entryLevel: Boolean? = null,
    val intern: Boolean? = null,
    val intervalHours: Int? = null,
    val notifyDiscord: Boolean? = null,
)
