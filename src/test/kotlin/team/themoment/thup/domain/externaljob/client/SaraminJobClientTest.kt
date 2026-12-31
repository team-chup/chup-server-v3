package team.themoment.thup.domain.externaljob.client

import com.sun.net.httpserver.HttpServer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.time.LocalDate

private const val ACCESS_KEY = "secret+key/=="

class SaraminJobClientTest :
    DescribeSpec({
        val requests = mutableListOf<Map<String, String>>()
        var status = 200
        var respond: (Map<String, String>) -> String = { "" }

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/job-search") { exchange ->
            val query =
                exchange.requestURI.rawQuery.split('&').associate {
                    val (name, value) = it.split('=', limit = 2)
                    name to URLDecoder.decode(value, Charsets.UTF_8)
                }
            requests += query
            val body = respond(query).toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        afterSpec { server.stop(0) }

        fun client(
            baseUrl: String = "http://127.0.0.1:${server.address.port}",
            accessKey: String = ACCESS_KEY,
        ) = SaraminJobClient(ExternalJobProperties(ExternalJobProperties.Saramin(accessKey, baseUrl)), jacksonObjectMapper())

        fun job(
            id: String = "\"27614114\"",
            jobType: String = "1",
            experience: String = "1",
            expiration: String = "\"1561820399\"",
            jobCode: String = """, "job-code": {"code": "84,87", "name": "백엔드/서버개발,웹개발"}""",
        ) = """
            {"url": "http://www.saramin.co.kr/zf_user/jobs/relay/view?rec_idx=27614114&utm_source=job-search-api",
             "active": 1,
             "company": {"detail": {"href": "http://www.saramin.co.kr", "name": "(주)사람인"}},
             "position": {"title": "백엔드 신입 채용", "location": {"code": "101050,101060", "name": "서울 > 관악구,서울 > 광진구"},
               "job-type": {"code": "$jobType", "name": "근무형태"},
               "job-mid-code": {"code": "2", "name": "IT개발·데이터"}$jobCode,
               "experience-level": {"code": $experience, "min": 0, "max": 0, "name": "신입"},
               "required-education-level": {"code": "0", "name": "학력무관"}},
             "salary": {"code": "0", "name": "회사내규에 따름"},
             "id": $id, "posting-timestamp": "1559191564", "opening-timestamp": "1559188800",
             "expiration-timestamp": $expiration, "close-type": {"code": "1", "name": "접수마감일"}}
            """

        fun jobs(vararg items: String) =
            """{"jobs": {"count": ${items.size}, "start": 0, "total": "${items.size}", "job": [${items.joinToString()}]}}"""

        val condition = ExternalJobSearchCondition("C++ 개발", listOf("2"), listOf("101000", "102000"), internOnly = false)

        beforeEach {
            requests.clear()
            status = 200
            respond = { jobs(job()) }
        }

        describe("검색") {
            it("조건을 인코딩해 보내고 응답을 공고로 바꾼다") {
                val result = client().search(condition)

                requests.single() shouldBe
                    mapOf(
                        "keywords" to "C++ 개발",
                        "job_mid_cd" to "2",
                        "loc_mcd" to "101000,102000",
                        "count" to "110",
                        "start" to "0",
                        "access-key" to ACCESS_KEY,
                    )
                result.invalidCount shouldBe 0
                val job = result.jobs.single()
                job.externalId shouldBe "27614114"
                job.companyName shouldBe "(주)사람인"
                job.title shouldBe "백엔드 신입 채용"
                job.employmentType shouldBe EmploymentType.FULL_TIME
                job.positionNames shouldContainExactly listOf("백엔드/서버개발", "웹개발")
                // 1561820399는 한국 시간으로 2019-06-29 23:59:59다
                job.recruitEnd shouldBe LocalDate.of(2019, 6, 29)
                job.recruitStart shouldBe LocalDate.of(2019, 5, 30)
                job.active shouldBe true
                job.entryLevel shouldBe true
                job.description shouldContain "근무지: 서울 > 관악구, 서울 > 광진구"
            }

            it("한 페이지를 가득 채우면 다음 페이지를 읽되 3페이지까지만 읽는다") {
                val page = jobs(*Array(110) { job() })
                respond = { page }

                client().search(condition).jobs shouldHaveSize 330

                requests.map { it["start"] } shouldContainExactly listOf("0", "1", "2")
            }

            it("인턴만 찾을 때는 인턴 근무형태를 조건으로 보낸다") {
                client().search(condition.copy(keyword = null, internOnly = true))

                requests.single()["job_type"] shouldBe "4,11"
                requests.single().containsKey("keywords") shouldBe false
            }

            it("근무형태와 경력 코드를 서비스 값으로 바꾼다") {
                respond = {
                    jobs(
                        job(jobType = "11", experience = "2"),
                        job(jobType = "20", experience = "3"),
                        job(jobType = "10", experience = "0"),
                        job(jobType = "5"),
                    )
                }

                val result = client().search(condition).jobs

                result.map { it.employmentType } shouldContainExactly
                    listOf(EmploymentType.INTERN, EmploymentType.INDUSTRIAL_FUNCTIONAL_PERSONNEL, EmploymentType.CONTRACT, null)
                result.map { it.entryLevel } shouldContainExactly listOf(false, true, true, true)
            }

            it("ID가 숫자로 와도 읽고, 직무 코드가 없으면 상위 직무명을 포지션으로 쓴다") {
                respond = { jobs(job(id = "27614114", jobCode = "")) }

                val job = client().search(condition).jobs.single()

                job.externalId shouldBe "27614114"
                job.positionNames shouldContainExactly listOf("IT개발·데이터")
            }

            it("마감일이 없는 공고는 읽지 못한 공고로 세고 나머지는 반환한다") {
                respond = { jobs(job(expiration = "null"), job()) }

                val result = client().search(condition)

                result.invalidCount shouldBe 1
                result.jobs shouldHaveSize 1
            }
        }

        describe("공고 번호 조회") {
            it("결과가 0건이면 원문이 내려간 것으로 보고 null을 반환한다") {
                respond = { """{"jobs": {"count": 0, "start": 0, "total": "0", "job": []}}""" }
                client().findById("27614114") shouldBe null

                respond = { """{"jobs": {"count": 0, "start": 0, "total": "0"}}""" }
                client().findById("27614114") shouldBe null

                requests.first()["id"] shouldBe "27614114"
            }

            it("형식이 다르거나 다른 공고가 오면 내려간 것으로 보지 않고 예외를 던진다") {
                respond = { """{"jobs": {}}""" }
                shouldThrow<ExternalJobClientException> { client().findById("27614114") }

                respond = { jobs(job()) }
                shouldThrow<ExternalJobClientException> { client().findById("1") }
            }
        }

        describe("오류") {
            it("오류 코드를 관리자가 알 수 있는 사유로 바꾼다") {
                respond = { """{"code": 4, "message": "일일 최대 요청 가능 횟수 초과"}""" }
                shouldThrow<ExternalJobClientException> { client().search(condition) }.message shouldContain "호출 한도"

                status = 403
                respond = { """{"code": 2, "message": "사용 불가능한 access-key 입니다."}""" }
                shouldThrow<ExternalJobClientException> { client().search(condition) }.message shouldContain "access-key가 올바르지"

                status = 502
                respond = { "<html>Bad Gateway</html>" }
                shouldThrow<ExternalJobClientException> { client().search(condition) }
            }

            it("연결에 실패해도 예외에 access-key를 남기지 않는다") {
                val exception =
                    shouldThrow<ExternalJobClientException> { client(baseUrl = "http://127.0.0.1:1").search(condition) }

                exception.stackTraceToString() shouldNotContain "secret"
                exception.cause shouldBe null
            }
        }

        it("access-key가 비어 있으면 사용할 수 없다") {
            client(accessKey = " ").isAvailable shouldBe false
            client().isAvailable shouldBe true
        }

        it("사람인 원문 링크에서만 공고 ID를 찾는다") {
            client().extractExternalId("https://www.saramin.co.kr/zf_user/jobs/relay/view?view_type=list&rec_idx=123") shouldBe "123"
            client().extractExternalId("https://www.wanted.co.kr/wd/1?rec_idx=123") shouldBe null
            client().extractExternalId("https://www.saramin.co.kr/zf_user/") shouldBe null
        }
    })
