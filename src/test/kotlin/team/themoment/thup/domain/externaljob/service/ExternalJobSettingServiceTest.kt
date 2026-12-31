package team.themoment.thup.domain.externaljob.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.dto.ExternalJobSettingRequest
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.support.externalJobSetting
import team.themoment.thup.support.oAuth2User
import team.themoment.thup.support.user
import java.util.Optional

class ExternalJobSettingServiceTest :
    DescribeSpec({
        val platform = ExternalPlatform.SARAMIN
        val settingRepository = mockk<ExternalJobSettingRepository>()
        val userRepository = mockk<UserRepository>()
        val clients = mockk<ExternalJobClients>()
        val service = ModifyExternalJobSettingService(settingRepository, userRepository, clients)
        val admin = oAuth2User(1L, Role.ADMIN)

        beforeEach {
            clearAllMocks()
            every { admin.getAttribute<Any>("id") } returns 1L
            every { userRepository.findById(1L) } returns Optional.of(user(id = 1L, role = Role.ADMIN))
            every { settingRepository.findByPlatformForUpdate(any()) } returns null
            every { settingRepository.saveAndFlush(any()) } answers { firstArg() }
            every { clients.findAvailable(platform) } returns mockk()
            every { clients.findAvailable(ExternalPlatform.WANTED) } returns null
        }

        fun modify(
            request: ExternalJobSettingRequest,
            target: ExternalPlatform = platform,
        ) = service.execute(admin, target, request)

        fun shouldFail(
            status: HttpStatus,
            request: ExternalJobSettingRequest,
            target: ExternalPlatform = platform,
        ) {
            shouldThrow<ExpectedException> { modify(request, target) }.statusCode shouldBe status
        }

        it("처음 저장하면 값을 정리해 만들고 저장한 관리자를 남긴다") {
            val response =
                modify(ExternalJobSettingRequest(enabled = true, keywords = listOf(" 백엔드 ", "백엔드", ""), regionCodes = listOf("101000")))

            response.enabled shouldBe true
            response.keywords shouldContainExactly listOf("백엔드")
            response.regionCodes shouldContainExactly listOf("101000")
            response.intervalHours shouldBe 24
        }

        it("생략한 값은 유지하고 빈 목록은 조건을 지운다") {
            val setting = externalJobSetting(enabled = false, keywords = listOf("백엔드"), entryLevel = true, intervalHours = 12)
            every { settingRepository.findByPlatformForUpdate(platform) } returns setting

            val response = modify(ExternalJobSettingRequest(keywords = emptyList()))

            response.keywords shouldBe emptyList()
            response.entryLevel shouldBe true
            response.intervalHours shouldBe 12
            setting.updatedBy.id shouldBe 1L
        }

        it("잘못된 값이면 400을 던진다") {
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(enabled = true))
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(keywords = listOf("백엔드,서버")))
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(keywords = List(11) { "키워드$it" }))
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(regionCodes = listOf("서울")))
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(intervalHours = 5))
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(intervalHours = 169))
            shouldFail(HttpStatus.BAD_REQUEST, ExternalJobSettingRequest(), ExternalPlatform.ETC)
        }

        it("연동이 없는 플랫폼은 새로 켤 수 없지만 조건은 저장할 수 있다") {
            val request = ExternalJobSettingRequest(enabled = true, keywords = listOf("백엔드"))

            shouldFail(HttpStatus.CONFLICT, request, ExternalPlatform.WANTED)
            modify(request.copy(enabled = false), ExternalPlatform.WANTED).available shouldBe false
        }

        it("켜 둔 플랫폼의 연동이 끊겨도 끌 수 있다") {
            every { settingRepository.findByPlatformForUpdate(platform) } returns externalJobSetting(enabled = true)
            every { clients.findAvailable(platform) } returns null

            modify(ExternalJobSettingRequest(enabled = false)).enabled shouldBe false
        }

        it("설정을 저장한 적 없는 플랫폼도 꺼진 기본값으로 보여주고 기타는 제외한다") {
            every { settingRepository.findAll() } returns listOf(externalJobSetting())
            every { clients.findAvailable(ExternalPlatform.JOBKOREA) } returns null

            val settings = QueryExternalJobSettingsService(settingRepository, clients).execute()

            settings.map { it.platform } shouldContainExactly
                listOf(ExternalPlatform.JOBKOREA, ExternalPlatform.WANTED, ExternalPlatform.SARAMIN)
            settings.map { it.enabled } shouldContainExactly listOf(false, false, true)
            settings.map { it.available } shouldContainExactly listOf(false, false, true)
        }
    })
