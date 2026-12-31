package team.themoment.thup.support

import io.mockk.every
import io.mockk.mockk
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.test.util.ReflectionTestUtils
import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.externaljob.client.ExternalJob
import team.themoment.thup.domain.externaljob.entity.ExternalJobSettingJpaEntity
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.program.entity.ProgramDetails
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.user.entity.UserJpaEntity
import team.themoment.thup.domain.user.entity.constant.Role
import java.time.LocalDate
import java.time.LocalDateTime

/** id는 DB가 채우는 값이라 setter가 막혀 있으므로 테스트에서만 리플렉션으로 주입한다. */
fun <T : Any> T.withId(id: Long): T = apply { ReflectionTestUtils.setField(this, "id", id) }

fun oAuth2User(
    id: Long,
    role: Role = Role.STUDENT,
): OAuth2User =
    mockk {
        every { getAttribute<Any>("id") } returns id
        every { authorities } returns listOf(role)
    }

fun user(
    id: Long = 1L,
    role: Role = Role.STUDENT,
    name: String = "홍길동",
    grade: Int? = 3,
): UserJpaEntity =
    UserJpaEntity(
        role = role,
        studentId = "3101",
        grade = grade,
        name = name,
        email = "student$id@gsm.hs.kr",
        approved = true,
    ).withId(id)

fun jobPosting(
    id: Long = 10L,
    companyName: String = "더모먼트",
    employmentType: EmploymentType = EmploymentType.FULL_TIME,
    recruitEnd: LocalDate = LocalDate.now().plusDays(7),
    status: JobPostingStatus = JobPostingStatus.RECRUITING,
    companyType: CompanyType = CompanyType.GENERAL,
    source: JobPostingSource = JobPostingSource.INTERNAL,
    collectedAt: LocalDate? = null,
    company: CompanyJpaEntity? = null,
    externalId: String? = null,
): JobPostingJpaEntity =
    JobPostingJpaEntity(
        createdBy = user(id = 99L, role = Role.ADMIN),
        companyName = companyName,
        companyType = companyType,
        description = "설명",
        employmentType = employmentType,
        recruitStart = LocalDate.now().minusDays(7),
        recruitEnd = recruitEnd,
        status = status,
        source = source,
        sourcePlatform = if (source == JobPostingSource.EXTERNAL) ExternalPlatform.WANTED else null,
        externalUrl = if (source == JobPostingSource.EXTERNAL) "https://www.wanted.co.kr/wd/1" else null,
        collectedAt = collectedAt,
        company = company,
        externalId = externalId,
    ).withId(id)

fun externalJob(
    externalId: String = "100",
    title: String = "백엔드 개발자 채용",
    companyName: String = "(주)더모먼트",
    employmentType: EmploymentType? = EmploymentType.FULL_TIME,
    positionNames: List<String> = listOf("백엔드"),
    recruitEnd: LocalDate = LocalDate.of(2026, 12, 31),
    active: Boolean = true,
    entryLevel: Boolean = true,
): ExternalJob =
    ExternalJob(
        externalId = externalId,
        url = "https://www.saramin.co.kr/zf_user/jobs/relay/view?rec_idx=$externalId",
        title = title,
        companyName = companyName,
        description = title,
        employmentType = employmentType,
        positionNames = positionNames,
        recruitStart = LocalDate.of(2026, 12, 1),
        recruitEnd = recruitEnd,
        active = active,
        entryLevel = entryLevel,
    )

fun externalJobSetting(
    enabled: Boolean = true,
    keywords: List<String> = listOf("백엔드"),
    entryLevel: Boolean = false,
    intern: Boolean = false,
    intervalHours: Int = 24,
    notifyDiscord: Boolean = false,
): ExternalJobSettingJpaEntity {
    val admin = user(id = 99L, role = Role.ADMIN)
    return ExternalJobSettingJpaEntity(platform = ExternalPlatform.SARAMIN, updatedBy = admin)
        .apply { update(admin, enabled, keywords, emptyList(), emptyList(), entryLevel, intern, intervalHours, notifyDiscord) }
        .withId(1L)
}

fun company(
    id: Long = 5L,
    name: String = "더모먼트",
    type: CompanyType = CompanyType.MOU,
    introduction: String? = "기업 소개",
    homepageUrl: String? = "https://themoment.team",
    mouStart: LocalDate? = null,
    mouEnd: LocalDate? = null,
): CompanyJpaEntity =
    CompanyJpaEntity(
        name = name,
        type = type,
        introduction = introduction,
        homepageUrl = homepageUrl,
        mouStart = mouStart,
        mouEnd = mouEnd,
    ).withId(id)

fun program(
    id: Long = 30L,
    title: String = "모의면접",
    startAt: LocalDateTime = LocalDateTime.now().plusDays(3),
    capacity: Int = 20,
    enrolledCount: Int = 0,
    selectionType: ProgramSelectionType = ProgramSelectionType.FIRST_COME,
    status: ProgramStatus = ProgramStatus.OPEN,
    details: ProgramDetails? = null,
): ProgramJpaEntity =
    ProgramJpaEntity(
        title = title,
        startAt = startAt,
        capacity = capacity,
        selectionType = selectionType,
        enrolledCount = enrolledCount,
        status = status,
        details = details,
    ).withId(id)

fun jobPosition(
    id: Long,
    jobPosting: JobPostingJpaEntity,
    name: String,
): JobPositionJpaEntity = JobPositionJpaEntity(jobPosting = jobPosting, name = name).withId(id)
