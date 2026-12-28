package team.themoment.thup.domain.program.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.data.domain.Limit
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramDetails
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramRecruitmentStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.oAuth2User
import team.themoment.thup.support.program
import team.themoment.thup.support.user
import java.time.Clock
import java.time.LocalDateTime
import java.util.Optional

class QueryStudentProgramsServiceTest :
    DescribeSpec({
        val programRepository = mockk<ProgramRepository>()
        val programApplicationRepository = mockk<ProgramApplicationRepository>()
        val userRepository = mockk<UserRepository>()

        // 날짜 경계에서도 D-day가 흔들리지 않는지 보도록 자정 직전으로 고정한다
        val now = LocalDateTime.of(2026, 12, 10, 23, 30)
        val clock = Clock.fixed(now.atZone(AppTimeZone.KST).toInstant(), AppTimeZone.KST)
        val service = QueryStudentProgramsService(programRepository, programApplicationRepository, userRepository, clock)

        val student = oAuth2User(1L)

        // 모집중 2개(진행 일시 5일 뒤, 3일 뒤), 마감 1개, 종료 2개(1일 전, 3일 전)
        val openLater = program(id = 1L, startAt = now.plusDays(5))
        val openSooner = program(id = 2L, startAt = now.plusDays(3))
        val closed = program(id = 3L, startAt = now.plusDays(2), details = ProgramDetails(applicationEndAt = now.minusHours(1)))
        val endedRecently = program(id = 4L, startAt = now.minusDays(1))
        val endedEarlier = program(id = 5L, startAt = now.minusDays(3), status = ProgramStatus.ENDED)

        fun givenPrograms(
            upcoming: List<ProgramJpaEntity>,
            ended: List<ProgramJpaEntity> = emptyList(),
            type: ProgramType? = null,
        ) {
            every { programRepository.findAllUpcomingForStudents(type, now) } returns upcoming
            every { programRepository.findRecentEndedForStudents(type, now, any()) } returns ended
        }

        beforeEach {
            clearAllMocks(answers = false)
            every { userRepository.findById(1L) } returns Optional.of(user(id = 1L, grade = 3))
            every { programApplicationRepository.findAllByUserIdAndProgramIdIn(1L, any()) } returns emptyList()
            givenPrograms(upcoming = listOf(closed, openLater, openSooner), ended = listOf(endedRecently, endedEarlier))
        }

        describe("프로그램 목록 조회") {
            it("모집중 → 마감 → 종료 순으로, 모집중·마감은 가까운 순, 종료는 최근 순으로 정렬한다") {
                val response = service.execute(student, type = null, status = null)

                response.map { it.id } shouldContainExactly listOf(2L, 1L, 3L, 4L, 5L)
                response.map { it.status } shouldContainExactly
                    listOf(
                        ProgramRecruitmentStatus.OPEN,
                        ProgramRecruitmentStatus.OPEN,
                        ProgramRecruitmentStatus.CLOSED,
                        ProgramRecruitmentStatus.ENDED,
                        ProgramRecruitmentStatus.ENDED,
                    )
            }

            it("모집중·마감 필터는 종료된 프로그램을 조회하지 않고 현재 시각 기준 모집 상태로 거른다") {
                service.execute(student, type = null, status = ProgramRecruitmentStatus.OPEN).map { it.id } shouldContainExactly
                    listOf(2L, 1L)
                service.execute(student, type = null, status = ProgramRecruitmentStatus.CLOSED).map { it.id } shouldContainExactly
                    listOf(3L)
                verify(exactly = 0) { programRepository.findRecentEndedForStudents(any(), any(), any()) }
            }

            it("종료 필터는 종료된 프로그램만 최근 50개까지 조회한다") {
                service.execute(student, type = null, status = ProgramRecruitmentStatus.ENDED).map { it.id } shouldContainExactly
                    listOf(4L, 5L)
                verify(exactly = 1) { programRepository.findRecentEndedForStudents(null, now, Limit.of(50)) }
                verify(exactly = 0) { programRepository.findAllUpcomingForStudents(any(), any()) }
            }

            it("유형 필터는 모집중·마감과 종료 조회 쿼리에 모두 넘긴다") {
                val lecture = program(id = 6L, startAt = now.plusDays(1), details = ProgramDetails(type = ProgramType.LECTURE))
                givenPrograms(listOf(lecture), type = ProgramType.LECTURE)

                val response = service.execute(student, type = ProgramType.LECTURE, status = null)

                response.map { it.type } shouldContainExactly listOf(ProgramType.LECTURE)
                verify(exactly = 1) { programRepository.findAllUpcomingForStudents(ProgramType.LECTURE, now) }
                verify(exactly = 1) { programRepository.findRecentEndedForStudents(ProgramType.LECTURE, now, Limit.of(50)) }
            }

            it("조건에 맞는 프로그램이 없으면 신청 내역을 조회하지 않는다") {
                givenPrograms(emptyList(), type = ProgramType.MENTORING)

                service.execute(student, type = ProgramType.MENTORING, status = null).shouldBeEmpty()
                verify(exactly = 0) { programApplicationRepository.findAllByUserIdAndProgramIdIn(any(), any()) }
            }

            it("존재하지 않는 사용자면 404를 반환한다") {
                every { userRepository.findById(1L) } returns Optional.empty()

                val exception = shouldThrow<ExpectedException> { service.execute(student, type = null, status = null) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("카드 정보") {
            it("신청 마감 D-day와 남은 자리를 반환하고, 마감 시각을 따로 정하지 않았으면 진행 일시를 마감으로 본다") {
                // 23:30 기준 1시간 뒤 마감은 날짜가 바뀌므로 D-1이다
                val deadline = now.plusHours(1)
                val withDeadline =
                    program(
                        id = 1L,
                        startAt = now.plusDays(5),
                        capacity = 20,
                        enrolledCount = 7,
                        details = ProgramDetails(applicationEndAt = deadline),
                    )
                val withoutDeadline = program(id = 2L, startAt = now.plusDays(4))
                givenPrograms(listOf(withDeadline, withoutDeadline))

                val response = service.execute(student, type = null, status = null).associateBy { it.id }

                response.getValue(1L).applicationDeadline shouldBe deadline
                response.getValue(1L).applicationDDay shouldBe 1L
                response.getValue(1L).remainingSeats shouldBe 13
                response.getValue(2L).applicationDeadline shouldBe withoutDeadline.startAt
                response.getValue(2L).applicationDDay shouldBe 4L
            }

            it("모집중이 아니면 D-day는 null이다") {
                val response = service.execute(student, type = null, status = null).filter { it.status != ProgramRecruitmentStatus.OPEN }

                response.map { it.applicationDDay }.toSet() shouldBe setOf(null)
            }

            it("신청 시작 전이면 모집중이지만 신청 시작 시각을 함께 내려 주고 신청할 수 없다") {
                val notYet =
                    program(
                        id = 1L,
                        startAt = now.plusDays(5),
                        details = ProgramDetails(applicationStartAt = now.plusDays(1), applicationEndAt = now.plusDays(3)),
                    )
                givenPrograms(listOf(notYet))

                val response = service.execute(student, type = null, status = null).single()

                response.status shouldBe ProgramRecruitmentStatus.OPEN
                response.applicationStartAt shouldBe now.plusDays(1)
                response.applicable shouldBe false
            }

            it("대상 학년이 아니면 eligible과 applicable이 false다") {
                val forFreshmen = program(id = 1L, startAt = now.plusDays(3), details = ProgramDetails(targetGrades = listOf(1)))
                givenPrograms(listOf(forFreshmen))

                val response = service.execute(student, type = null, status = null).single()

                response.targetGrades shouldContainExactly listOf(1)
                response.eligible shouldBe false
                response.applicable shouldBe false
            }

            it("대상 학년이고 모집중이며 자리가 남았고 신청하지 않았으면 신청할 수 있다") {
                val target = program(id = 1L, startAt = now.plusDays(3), details = ProgramDetails(targetGrades = listOf(3)))
                givenPrograms(listOf(target))

                val response = service.execute(student, type = null, status = null).single()

                response.eligible shouldBe true
                response.applicable shouldBe true
                response.applied shouldBe false
                response.applicationStatus shouldBe null
            }

            it("이미 신청했거나 정원이 찼거나 학생이 아니면 신청할 수 없다") {
                val applied = program(id = 1L, startAt = now.plusDays(3))
                val full = program(id = 2L, startAt = now.plusDays(4), capacity = 10, enrolledCount = 10)
                givenPrograms(listOf(applied, full))
                every { programApplicationRepository.findAllByUserIdAndProgramIdIn(1L, listOf(1L, 2L)) } returns
                    listOf(ProgramApplicationJpaEntity(applied, user(id = 1L), ProgramApplicationStatus.PENDING))

                val response = service.execute(student, type = null, status = null).associateBy { it.id }

                response.getValue(1L).applied shouldBe true
                response.getValue(1L).applicationStatus shouldBe ProgramApplicationStatus.PENDING
                response.getValue(1L).applicable shouldBe false
                response.getValue(2L).applicable shouldBe false

                every { userRepository.findById(1L) } returns Optional.of(user(id = 1L, role = Role.ADMIN))
                every { programApplicationRepository.findAllByUserIdAndProgramIdIn(1L, any()) } returns emptyList()
                service.execute(student, type = null, status = ProgramRecruitmentStatus.OPEN).map { it.applicable }.toSet() shouldBe
                    setOf(false)
            }
        }
    })
