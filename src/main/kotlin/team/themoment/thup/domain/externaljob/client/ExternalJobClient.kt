package team.themoment.thup.domain.externaljob.client

import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import java.time.LocalDate

/** 외부 채용 플랫폼 연동. 플랫폼을 추가하려면 이 인터페이스를 구현해 빈으로 등록한다. */
interface ExternalJobClient {
    val platform: ExternalPlatform

    /** 인증키가 설정되어 실제로 호출할 수 있는지 여부 */
    val isAvailable: Boolean

    /** 조건에 맞는 공고를 최신순으로 조회한다. 호출할 수 없거나 응답이 잘못되면 [ExternalJobClientException]을 던진다. */
    fun search(condition: ExternalJobSearchCondition): ExternalJobSearchResult

    /** 공고 ID로 원문을 조회한다. 원문이 내려가 더는 조회되지 않으면 null을 반환한다. */
    fun findById(externalId: String): ExternalJob?

    /** 관리자가 직접 등록한 공고의 원문 링크에서 공고 ID를 찾는다. */
    fun extractExternalId(url: String): String?
}

data class ExternalJobSearchCondition(
    // null이면 키워드 없이 나머지 조건으로만 찾는다
    val keyword: String?,
    val jobCodes: List<String>,
    val regionCodes: List<String>,
    val internOnly: Boolean,
)

data class ExternalJobSearchResult(
    val jobs: List<ExternalJob>,
    // 필수 값이 없어 읽지 못한 공고 수
    val invalidCount: Int,
)

data class ExternalJob(
    val externalId: String,
    val url: String,
    val title: String,
    val companyName: String,
    val description: String,
    // 아르바이트처럼 서비스에 없는 고용 형태이면 null
    val employmentType: EmploymentType?,
    val positionNames: List<String>,
    val recruitStart: LocalDate,
    val recruitEnd: LocalDate,
    val active: Boolean,
    // 신입이 지원할 수 있는 공고인지 여부
    val entryLevel: Boolean,
)

/** 메시지를 관리자 화면과 로그에 그대로 쓰므로 인증키가 담긴 요청 주소나 응답 본문을 넣지 않는다. */
class ExternalJobClientException(
    override val message: String,
) : RuntimeException(message)
