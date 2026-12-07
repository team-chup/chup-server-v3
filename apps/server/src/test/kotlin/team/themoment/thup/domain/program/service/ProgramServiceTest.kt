package team.themoment.thup.domain.program.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.oAuth2User
import team.themoment.thup.support.program
import team.themoment.thup.support.user
import java.time.LocalDateTime
import java.util.Optional

class ProgramServiceTest :
    DescribeSpec({
        val programRepository = mockk<ProgramRepository>()
        val programApplicationRepository = mockk<ProgramApplicationRepository>()
        val userRepository = mockk<UserRepository>()
        val createService = CreateProgramService(programRepository)
        val modifyService = ModifyProgramService(programRepository)
        val deleteService = DeleteProgramService(programRepository, programApplicationRepository)
        val applyService = ApplyProgramService(programRepository, programApplicationRepository, userRepository)
        val cancelService = CancelProgramApplicationService(programRepository, programApplicationRepository)

        val startAt = LocalDateTime.of(2026, 12, 10, 14, 0)
        val student = oAuth2User(1L)

        beforeEach {
            clearAllMocks(answers = false)
            every { programRepository.save(any<ProgramJpaEntity>()) } answers { firstArg() }
            every { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) } answers { firstArg() }
            every { programApplicationRepository.delete(any<ProgramApplicationJpaEntity>()) } just runs
            every { programApplicationRepository.existsByProgramIdAndUserId(any(), any()) } returns false
            every { userRepository.findById(1L) } returns Optional.of(user(id = 1L))
        }

        describe("프로그램 등록") {
            it("신청 인원 0명으로 등록하고 남은자리는 정원과 같다") {
                val response = createService.execute(" 모의면접 ", startAt, 20, ProgramSelectionType.REVIEW)

                response.title shouldBe "모의면접"
                response.enrolledCount shouldBe 0
                response.remainingSeats shouldBe 20
                response.selectionType shouldBe ProgramSelectionType.REVIEW
                response.status shouldBe ProgramStatus.OPEN
                verify(exactly = 1) { programRepository.save(any<ProgramJpaEntity>()) }
            }

            it("제목이 비어 있으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("  ", startAt, 20, ProgramSelectionType.FIRST_COME) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("일시가 없으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("모의면접", null, 20, ProgramSelectionType.FIRST_COME) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("정원이 1명 미만이면 400을 반환한다") {
                val exception =
                    shouldThrow<ExpectedException> { createService.execute("모의면접", startAt, 0, ProgramSelectionType.FIRST_COME) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("선발 방식이 없으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("모의면접", startAt, 20, null) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }
        }

        describe("프로그램 수정") {
            it("신청 인원은 그대로 두고 나머지 값을 바꾼다") {
                val existing = program(id = 30L, capacity = 20, enrolledCount = 5)
                every { programRepository.findByIdForUpdate(30L) } returns existing

                val response = modifyService.execute(30L, "취업 특강", startAt, 30)

                response.title shouldBe "취업 특강"
                response.capacity shouldBe 30
                response.enrolledCount shouldBe 5
                response.remainingSeats shouldBe 25
            }

            it("정원을 현재 신청 인원보다 적게 줄이면 400을 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, capacity = 20, enrolledCount = 15)

                val exception = shouldThrow<ExpectedException> { modifyService.execute(30L, "모의면접", startAt, 10) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("존재하지 않는 프로그램이면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(99L) } returns null

                val exception = shouldThrow<ExpectedException> { modifyService.execute(99L, "모의면접", startAt, 10) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("프로그램 삭제") {
            it("신청자가 없으면 프로그램을 삭제한다") {
                val existing = program(id = 30L)
                every { programRepository.findByIdForUpdate(30L) } returns existing
                every { programApplicationRepository.existsByProgramId(30L) } returns false
                every { programRepository.delete(existing) } just runs

                deleteService.execute(30L)

                verify(exactly = 1) { programRepository.delete(existing) }
            }

            it("신청자가 있으면 신청 내역을 보존하고 프로그램을 취소 상태로 바꾼다") {
                val existing = program(id = 30L, enrolledCount = 3)
                every { programRepository.findByIdForUpdate(30L) } returns existing
                every { programApplicationRepository.existsByProgramId(30L) } returns true

                deleteService.execute(30L)

                existing.status shouldBe ProgramStatus.CANCELLED
                existing.enrolledCount shouldBe 3
                verify(exactly = 0) { programRepository.delete(any<ProgramJpaEntity>()) }
                verify(exactly = 0) { programApplicationRepository.delete(any<ProgramApplicationJpaEntity>()) }
            }

            it("존재하지 않는 프로그램이면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(99L) } returns null

                val exception = shouldThrow<ExpectedException> { deleteService.execute(99L) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("프로그램 신청") {
            val upcoming = { LocalDateTime.now(AppTimeZone.KST).plusDays(3) }

            it("선착순이면 신청을 확정하고 신청 인원을 1 늘린다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5)
                val saved = slot<ProgramApplicationJpaEntity>()
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.save(capture(saved)) } answers { firstArg() }

                val response = applyService.execute(student, 30L)

                saved.captured.status shouldBe ProgramApplicationStatus.CONFIRMED
                target.enrolledCount shouldBe 6
                response.remainingSeats shouldBe 14
                response.applied shouldBe true
                response.applicationStatus shouldBe ProgramApplicationStatus.CONFIRMED
            }

            it("검토 후 선발이면 대기 상태로 저장하고 신청 인원은 그대로 둔다") {
                val target =
                    program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5, selectionType = ProgramSelectionType.REVIEW)
                val saved = slot<ProgramApplicationJpaEntity>()
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.save(capture(saved)) } answers { firstArg() }

                val response = applyService.execute(student, 30L)

                saved.captured.status shouldBe ProgramApplicationStatus.PENDING
                target.enrolledCount shouldBe 5
                response.remainingSeats shouldBe 15
                response.applied shouldBe true
                response.applicationStatus shouldBe ProgramApplicationStatus.PENDING
            }

            it("학생 계정이 아니면 400을 반환하고 정원에 반영하지 않는다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5)
                every { userRepository.findById(1L) } returns Optional.of(user(id = 1L, role = Role.ADMIN))
                every { programRepository.findByIdForUpdate(30L) } returns target

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
                target.enrolledCount shouldBe 5
                verify(exactly = 0) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("취소된 프로그램이면 409를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = upcoming(), status = ProgramStatus.CANCELLED)

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("이미 신청했으면 409를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, startAt = upcoming())
                every { programApplicationRepository.existsByProgramIdAndUserId(30L, 1L) } returns true

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("정원이 찼으면 409를 반환하고 저장하지 않는다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = upcoming(), capacity = 10, enrolledCount = 10)

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("이미 시작한 프로그램이면 409를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = LocalDateTime.now(AppTimeZone.KST).minusMinutes(1))

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("존재하지 않는 프로그램이면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(99L) } returns null

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 99L) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("프로그램 신청 취소") {
            val upcoming = { LocalDateTime.now(AppTimeZone.KST).plusDays(3) }

            fun application(
                target: ProgramJpaEntity,
                status: ProgramApplicationStatus,
            ) = ProgramApplicationJpaEntity(program = target, user = user(id = 1L), status = status)

            it("확정된 신청이면 신청 내역을 지우고 신청 인원을 1 줄인다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5)
                val confirmed = application(target, ProgramApplicationStatus.CONFIRMED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns confirmed

                val response = cancelService.execute(student, 30L)

                target.enrolledCount shouldBe 4
                response.applied shouldBe false
                response.applicationStatus shouldBe null
                verify(exactly = 1) { programApplicationRepository.delete(confirmed) }
            }

            it("대기 중인 신청이면 신청 내역만 지우고 신청 인원은 그대로 둔다") {
                val target =
                    program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5, selectionType = ProgramSelectionType.REVIEW)
                val pending = application(target, ProgramApplicationStatus.PENDING)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns pending

                cancelService.execute(student, 30L)

                target.enrolledCount shouldBe 5
                verify(exactly = 1) { programApplicationRepository.delete(pending) }
            }

            it("미선발 신청이면 409를 반환하고 지우지 않는다") {
                val target = program(id = 30L, startAt = upcoming(), selectionType = ProgramSelectionType.REVIEW)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns
                    application(target, ProgramApplicationStatus.REJECTED)

                val exception = shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.delete(any<ProgramApplicationJpaEntity>()) }
            }

            it("취소된 프로그램이면 409를 반환하고 신청 내역을 보존한다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = upcoming(), status = ProgramStatus.CANCELLED)

                val exception = shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.delete(any<ProgramApplicationJpaEntity>()) }
            }

            it("신청 내역이 없으면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, startAt = upcoming())
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns null

                val exception = shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }

            it("이미 시작한 프로그램이면 409를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = LocalDateTime.now(AppTimeZone.KST).minusMinutes(1))

                val exception = shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
            }
        }
    })
