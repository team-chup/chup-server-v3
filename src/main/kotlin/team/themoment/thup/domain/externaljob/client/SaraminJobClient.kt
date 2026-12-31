package team.themoment.thup.domain.externaljob.client

import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.util.JobPostingSourceResolver
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.global.util.HttpUrlValidator
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * 사람인 채용공고 API 연동. 명세: https://oapi.saramin.co.kr/guide/job-search
 *
 * 하루 500회까지만 호출할 수 있어 검색 한 번에 읽는 페이지 수를 제한한다.
 */
@Component
class SaraminJobClient(
    properties: ExternalJobProperties,
    private val objectMapper: ObjectMapper,
) : ExternalJobClient {
    private val accessKey =
        properties.saramin.accessKey
            ?.trim()
            .orEmpty()
    private val restClient: RestClient

    init {
        val requestFactory = SimpleClientHttpRequestFactory()
        requestFactory.setConnectTimeout(Duration.ofSeconds(3))
        requestFactory.setReadTimeout(Duration.ofSeconds(10))
        restClient =
            RestClient
                .builder()
                .baseUrl(properties.saramin.baseUrl)
                .requestFactory(requestFactory)
                .build()
    }

    override val platform = ExternalPlatform.SARAMIN

    override val isAvailable: Boolean
        get() = accessKey.isNotEmpty()

    override fun search(condition: ExternalJobSearchCondition): ExternalJobSearchResult {
        val params =
            buildMap {
                condition.keyword?.let { put("keywords", it) }
                if (condition.jobCodes.isNotEmpty()) put("job_mid_cd", condition.jobCodes.joinToString(","))
                if (condition.regionCodes.isNotEmpty()) put("loc_mcd", condition.regionCodes.joinToString(","))
                if (condition.internOnly) put("job_type", INTERN_CODES.joinToString(","))
                put("count", PAGE_SIZE.toString())
            }

        val jobs = mutableListOf<ExternalJob>()
        var invalidCount = 0
        for (page in 0 until MAX_PAGES) {
            val nodes = request(params + ("start" to page.toString()))
            nodes.forEach { node -> parse(node)?.let(jobs::add) ?: invalidCount++ }
            if (nodes.size < PAGE_SIZE) break
        }
        return ExternalJobSearchResult(jobs, invalidCount)
    }

    override fun findById(externalId: String): ExternalJob? {
        val node = request(mapOf("id" to externalId)).firstOrNull() ?: return null
        val job = parse(node)
        // 다른 공고가 오면 원문이 내려갔는지 판단할 수 없으므로 마감 처리하지 않도록 예외로 알린다
        if (job == null || job.externalId != externalId) {
            throw ExternalJobClientException("사람인 응답을 읽을 수 없습니다.")
        }
        return job
    }

    override fun extractExternalId(url: String): String? =
        if (url.contains("saramin.co.kr", ignoreCase = true)) REC_IDX.find(url)?.groupValues?.get(1) else null

    private fun request(params: Map<String, String>): List<JsonNode> {
        val variables = params + ("access-key" to accessKey)
        val body =
            try {
                restClient
                    .get()
                    .uri { builder ->
                        builder.path("/job-search")
                        variables.keys.forEach { builder.queryParam(it, "{$it}") }
                        builder.build(variables)
                    }.accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    // 오류도 본문의 code로 구분하므로 상태 코드만으로 예외를 던지지 않는다
                    .onStatus({ it.isError }) { _, _ -> }
                    .body(ByteArray::class.java)
            } catch (e: RestClientException) {
                // 원래 예외의 메시지에는 access-key가 담긴 요청 주소가 들어 있어 넘기지 않는다
                throw ExternalJobClientException("사람인 서버에 연결할 수 없습니다.")
            }

        val root =
            try {
                objectMapper.readTree(body ?: ByteArray(0))
            } catch (e: JacksonException) {
                throw ExternalJobClientException("사람인 응답을 읽을 수 없습니다.")
            }
        val jobs = root.path("jobs")
        if (!jobs.isObject) {
            throw ExternalJobClientException(errorMessage(root))
        }
        val job = jobs.path("job")
        return when {
            job.isArray -> job.toList()

            job.isObject -> listOf(job)

            // 결과가 없다고 명시한 응답만 빈 결과로 본다. 형식이 바뀐 응답을 원문이 내려간 것으로 오해하지 않기 위함이다
            jobs.path("total").asInt(-1) == 0 || jobs.path("count").asInt(-1) == 0 -> emptyList()

            else -> throw ExternalJobClientException("사람인 응답을 읽을 수 없습니다.")
        }
    }

    private fun errorMessage(root: JsonNode): String {
        val code = root.path("code").asInt(root.path("result").path("code").asInt(0))
        return when (code) {
            1, 2 -> "사람인 access-key가 올바르지 않습니다."
            3 -> "사람인 수집 조건이 올바르지 않습니다."
            4 -> "사람인 일일 호출 한도를 넘었습니다."
            else -> "사람인 서버에서 오류가 발생했습니다."
        }
    }

    /** 필수 값이 없으면 null을 반환한다. */
    private fun parse(node: JsonNode): ExternalJob? {
        val position = node.path("position")
        val externalId = node.text("id") ?: return null
        val url = node.text("url")?.takeIf { it.length <= JobPostingSourceResolver.MAX_URL_LENGTH && HttpUrlValidator.isHttpUrl(it) }
        val title = position.text("title")
        val companyName = node.path("company").path("detail").text("name")
        val recruitEnd = node.date("expiration-timestamp")
        if (externalId.length > MAX_ID_LENGTH || url == null || title == null || companyName == null || recruitEnd == null) {
            return null
        }

        val jobTypeCodes = position.path("job-type").codes()
        return ExternalJob(
            externalId = externalId,
            url = url,
            title = title.take(MAX_TITLE_LENGTH),
            companyName = companyName.take(MAX_NAME_LENGTH),
            description = describe(title, position, node),
            employmentType = employmentTypeOf(jobTypeCodes),
            positionNames = positionNames(position, title),
            recruitStart = node.date("opening-timestamp") ?: node.date("posting-timestamp") ?: LocalDate.now(AppTimeZone.KST),
            recruitEnd = recruitEnd,
            active = node.path("active").asInt(0) == 1,
            entryLevel = position.path("experience-level").codes().any { it in ENTRY_LEVEL_CODES },
        )
    }

    /** 검색 API는 상세 요강을 주지 않으므로 받은 항목을 모아 설명을 만든다. */
    private fun describe(
        title: String,
        position: JsonNode,
        node: JsonNode,
    ): String =
        listOfNotNull(
            title,
            position.path("location").text("name")?.let { "근무지: ${it.replace(",", ", ")}" },
            position.path("job-type").text("name")?.let { "근무 형태: $it" },
            position.path("experience-level").text("name")?.let { "경력: $it" },
            position.path("required-education-level").text("name")?.let { "학력: $it" },
            node.path("salary").text("name")?.let { "급여: $it" },
            node
                .path("close-type")
                .takeIf { it.path("code").asInt(1) != CLOSE_TYPE_DEADLINE }
                ?.text("name")
                ?.let { "마감 방식: $it" },
        ).joinToString("\n").take(MAX_DESCRIPTION_LENGTH)

    private fun positionNames(
        position: JsonNode,
        title: String,
    ): List<String> {
        val names = position.path("job-code").text("name") ?: position.path("job-mid-code").text("name") ?: title.replace(",", " ")
        return names
            .split(',')
            .map { it.trim().take(MAX_NAME_LENGTH) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_POSITIONS)
    }

    private fun employmentTypeOf(codes: List<Int>): EmploymentType? =
        when {
            codes.any { it in INDUSTRIAL_CODES } -> EmploymentType.INDUSTRIAL_FUNCTIONAL_PERSONNEL
            codes.any { it in FULL_TIME_CODES } -> EmploymentType.FULL_TIME
            codes.any { it in INTERN_CODES } -> EmploymentType.INTERN
            codes.any { it in CONTRACT_CODES } -> EmploymentType.CONTRACT
            else -> null
        }

    // 같은 항목이 숫자로도 문자열로도 오므로 문자열로 맞춰 읽는다
    private fun JsonNode.text(name: String): String? =
        path(name)
            .asString("")
            .trim()
            .ifEmpty { null }

    private fun JsonNode.codes(): List<Int> = text("code").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }

    private fun JsonNode.date(name: String): LocalDate? =
        text(name)
            ?.toLongOrNull()
            ?.takeIf { it in 1..MAX_TIMESTAMP }
            ?.let { Instant.ofEpochSecond(it).atZone(AppTimeZone.KST).toLocalDate() }

    companion object {
        private const val PAGE_SIZE = 110 // API가 허용하는 최댓값
        private const val MAX_PAGES = 3
        private const val MAX_ID_LENGTH = 50
        private const val MAX_TITLE_LENGTH = 255
        private const val MAX_NAME_LENGTH = 100
        private const val MAX_DESCRIPTION_LENGTH = 2000
        private const val MAX_POSITIONS = 10
        private const val MAX_TIMESTAMP = 253_402_214_400L // 9999-12-31
        private const val CLOSE_TYPE_DEADLINE = 1

        // 근무형태 코드표: https://oapi.saramin.co.kr/guide/code-table1
        private val FULL_TIME_CODES = setOf(1, 17) // 정규직, 무기계약직
        private val CONTRACT_CODES = setOf(2, 10, 16, 18) // 계약직, 계약직(정규직 전환가능), 기간제, 전문계약직
        private val INTERN_CODES = setOf(4, 11) // 인턴직, 인턴직(정규직 전환가능)
        private val INDUSTRIAL_CODES = setOf(3, 20) // 병역특례, 산업기능요원
        private val ENTRY_LEVEL_CODES = setOf(0, 1, 3) // 경력무관, 신입, 신입/경력
        private val REC_IDX = Regex("[?&]rec_idx=(\\d+)")
    }
}
