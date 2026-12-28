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
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Limit
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.MyProgramApplicationStatus
import team.themoment.thup.domain.program.dto.ProgramWriteRequest
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramAttendance
import team.themoment.thup.domain.program.entity.ProgramDetails
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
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
import team.themoment.thup.support.withId
import java.time.LocalDateTime
import java.util.Optional

class ProgramServiceTest :
    DescribeSpec({
        val programRepository = mockk<ProgramRepository>()
        val programApplicationRepository = mockk<ProgramApplicationRepository>()
        val userRepository = mockk<UserRepository>()
        val attachments = mockk<ProgramAttachments>()
        val events = mockk<ApplicationEventPublisher>(relaxUnitFun = true)
        val enrollment = ProgramEnrollment(programApplicationRepository)
        val createService = CreateProgramService(programRepository, attachments, events)
        val modifyService = ModifyProgramService(programRepository, programApplicationRepository, attachments, enrollment)
        val deleteService = DeleteProgramService(programRepository, programApplicationRepository, attachments)
        val applyService = ApplyProgramService(programRepository, enrollment, userRepository)
        val cancelService = CancelProgramApplicationService(programRepository, programApplicationRepository, enrollment)
        val manageService = ManageProgramApplicantsService(programRepository, programApplicationRepository, userRepository, enrollment)
        val queryApplicants = QueryProgramApplicantsService(programRepository, programApplicationRepository)

        val startAt = LocalDateTime.of(2026, 12, 10, 14, 0)
        val student = oAuth2User(1L)
        val request =
            ProgramWriteRequest(
                title = "모의면접",
                startAt = startAt,
                capacity = 20,
                type = ProgramType.MOCK_INTERVIEW,
                selectionType = ProgramSelectionType.FIRST_COME,
            )

        beforeEach {
            clearAllMocks(answers = false)
            every { programRepository.save(any<ProgramJpaEntity>()) } answers {
                firstArg<ProgramJpaEntity>().withId(30L)
            }
            every { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) } answers { firstArg() }
            every { programApplicationRepository.delete(any<ProgramApplicationJpaEntity>()) } just runs
            every { programApplicationRepository.findByProgramIdAndUserId(any(), any()) } returns null
            every { programApplicationRepository.flush() } just runs
            every { programApplicationRepository.findAllByProgramIdAndStatusOrderByAppliedAtAscIdAsc(any(), any(), any()) } returns
                emptyList()
            every { programApplicationRepository.existsByProgramId(any()) } returns false
            every { userRepository.findById(1L) } returns Optional.of(user(id = 1L))
            every { programApplicationRepository.countByProgramIdAndStatusNot(any(), any()) } returns 0
            every { attachments.query(any()) } returns emptyList()
            every { attachments.replace(any(), any(), any()) } returns emptyList()
            every { attachments.removeAll(any()) } just runs
        }

        describe("프로그램 등록") {
            it("신청 인원 0명으로 등록하고 남은자리는 정원과 같다") {
                val response = createService.execute(request.copy(title = " 모의면접 ", selectionType = ProgramSelectionType.REVIEW))

                response.title shouldBe "모의면접"
                response.enrolledCount shouldBe 0
                response.remainingSeats shouldBe 20
                response.selectionType shouldBe ProgramSelectionType.REVIEW
                response.type shouldBe ProgramType.MOCK_INTERVIEW
                response.status shouldBe ProgramStatus.OPEN
                verify(exactly = 1) { programRepository.save(any<ProgramJpaEntity>()) }
                verify(exactly = 1) { events.publishEvent(ProgramCreated(30L, "모의면접", startAt, 20)) }
            }

            it("제목이 비어 있으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute(request.copy(title = "  ")) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("일시가 없으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute(request.copy(startAt = null)) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("정원이 1명 미만이면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute(request.copy(capacity = 0)) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("선발 방식이 없으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute(request.copy(selectionType = null)) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("유형이 없으면 400을 반환하고 저장하지 않는다") {
                val exception = shouldThrow<ExpectedException> { createService.execute(request.copy(type = null)) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
                verify(exactly = 0) { programRepository.save(any<ProgramJpaEntity>()) }
            }
        }

        describe("프로그램 수정") {
            it("신청 인원은 그대로 두고 나머지 값을 바꾼다") {
                val existing = program(id = 30L, capacity = 20, enrolledCount = 5)
                every { programRepository.findByIdForUpdate(30L) } returns existing

                every { programApplicationRepository.countByProgramIdAndStatusNot(30L, ProgramApplicationStatus.CANCELLED) } returns 40

                val response = modifyService.execute(30L, request.copy(title = "취업 특강", capacity = 30))

                response.title shouldBe "취업 특강"
                response.capacity shouldBe 30
                response.enrolledCount shouldBe 5
                response.remainingSeats shouldBe 25
                response.applicantCount shouldBe 40
            }

            it("정원을 현재 신청 인원보다 적게 줄이면 400을 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, capacity = 20, enrolledCount = 15)

                val exception = shouldThrow<ExpectedException> { modifyService.execute(30L, request.copy(capacity = 10)) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("존재하지 않는 프로그램이면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(99L) } returns null

                val exception = shouldThrow<ExpectedException> { modifyService.execute(99L, request.copy(capacity = 10)) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("프로그램 삭제") {
            it("신청 내역이 없으면 첨부파일과 프로그램을 삭제한다") {
                val existing = program(id = 30L)
                every { programRepository.findByIdForUpdate(30L) } returns existing
                every { programRepository.delete(existing) } just runs

                deleteService.execute(30L)

                verify { attachments.removeAll(30L) }
                verify { programRepository.delete(existing) }
            }

            it("확정 인원이 0명이어도 신청 기록이 있으면 취소한다") {
                val existing = program(id = 30L)
                every { programRepository.findByIdForUpdate(30L) } returns existing
                every { programApplicationRepository.existsByProgramId(30L) } returns true

                deleteService.execute(30L)

                existing.status shouldBe ProgramStatus.CANCELLED
                verify(exactly = 0) { programRepository.delete(any<ProgramJpaEntity>()) }
                verify(exactly = 0) { attachments.removeAll(any()) }
            }

            it("존재하지 않는 프로그램을 삭제하면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(99L) } returns null

                shouldThrow<ExpectedException> { deleteService.execute(99L) }.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("프로그램 신청") {
            val upcoming = { LocalDateTime.now(AppTimeZone.KST).plusDays(3) }

            it("신청 내역을 저장하고 신청 인원을 1 늘린다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5)
                val saved = slot<ProgramApplicationJpaEntity>()
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.save(capture(saved)) } answers { firstArg() }

                val response = applyService.execute(student, 30L)

                target.enrolledCount shouldBe 6
                response.remainingSeats shouldBe 14
                response.applied shouldBe true
                response.applicationStatus shouldBe ProgramApplicationStatus.CONFIRMED
                saved.captured.status shouldBe ProgramApplicationStatus.CONFIRMED
                verify(exactly = 1) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("검토 후 선발은 대기 상태로 저장하며 정원을 차감하지 않는다") {
                val target =
                    program(id = 30L, startAt = upcoming(), capacity = 2, enrolledCount = 1, selectionType = ProgramSelectionType.REVIEW)
                val saved = slot<ProgramApplicationJpaEntity>()
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.save(capture(saved)) } answers { firstArg() }

                applyService.execute(student, 30L).applicationStatus shouldBe ProgramApplicationStatus.PENDING
                target.enrolledCount shouldBe 1
                saved.captured.status shouldBe ProgramApplicationStatus.PENDING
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

            it("신청 시작 전에는 신청할 수 없다") {
                val target = program(id = 30L, startAt = upcoming())
                target.update(target.title, target.startAt, target.capacity, ProgramDetails(applicationStartAt = upcoming().minusDays(1)))
                every { programRepository.findByIdForUpdate(30L) } returns target

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("취소된 프로그램에는 새로 신청할 수 없다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, status = ProgramStatus.CANCELLED)

                shouldThrow<ExpectedException> { applyService.execute(student, 30L) }.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("이미 신청했으면 409를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, startAt = upcoming())
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns
                    ProgramApplicationJpaEntity(program(id = 30L), user(id = 1L), ProgramApplicationStatus.WAITLISTED)

                val exception = shouldThrow<ExpectedException> { applyService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("선착순 정원이 찼으면 대기 신청으로 저장하고 정원은 늘리지 않는다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 10, enrolledCount = 10)
                val saved = slot<ProgramApplicationJpaEntity>()
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.save(capture(saved)) } answers { firstArg() }

                val response = applyService.execute(student, 30L)

                response.applied shouldBe true
                response.applicationStatus shouldBe ProgramApplicationStatus.WAITLISTED
                response.remainingSeats shouldBe 0
                target.enrolledCount shouldBe 10
                saved.captured.status shouldBe ProgramApplicationStatus.WAITLISTED
            }

            it("검토 후 선발은 정원이 찼으면 409를 반환하고 저장하지 않는다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = upcoming(), capacity = 10, enrolledCount = 10, selectionType = ProgramSelectionType.REVIEW)

                shouldThrow<ExpectedException> { applyService.execute(student, 30L) }.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { programApplicationRepository.save(any<ProgramApplicationJpaEntity>()) }
            }

            it("취소했던 신청은 지우고 새로 신청한다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5)
                val cancelled = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CANCELLED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns cancelled

                applyService.execute(student, 30L).applicationStatus shouldBe ProgramApplicationStatus.CONFIRMED

                target.enrolledCount shouldBe 6
                verify(exactly = 1) { programApplicationRepository.delete(cancelled) }
                verify(exactly = 1) { programApplicationRepository.flush() }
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

        describe("프로그램 신청자 관리") {
            it("관리자가 선발하면 정원을 차감하고 같은 요청을 반복해도 한 번만 반영된다") {
                val target = program(id = 30L, capacity = 1, selectionType = ProgramSelectionType.REVIEW)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.PENDING)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndId(30L, 71L) } returns application

                manageService.select(30L, 71L, true).status shouldBe ProgramApplicationStatus.CONFIRMED
                manageService.select(30L, 71L, true)
                target.enrolledCount shouldBe 1
                shouldThrow<ExpectedException> { manageService.select(30L, 71L, false) }.statusCode shouldBe HttpStatus.CONFLICT
                target.enrolledCount shouldBe 1
            }

            it("대기자를 미선발 처리하면 정원은 변하지 않고 신청자 목록에 상태가 표시된다") {
                val target = program(id = 30L, selectionType = ProgramSelectionType.REVIEW)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.PENDING)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programRepository.existsById(30L) } returns true
                every { programApplicationRepository.findByProgramIdAndId(30L, 71L) } returns application
                every { programApplicationRepository.findAllWithUserByProgramId(30L) } returns listOf(application)

                queryApplicants.execute(30L).single().status shouldBe ProgramApplicationStatus.PENDING
                manageService.select(30L, 71L, false).status shouldBe ProgramApplicationStatus.REJECTED
                queryApplicants.execute(30L).single().status shouldBe ProgramApplicationStatus.REJECTED
                target.enrolledCount shouldBe 0
            }

            it("정원이 이미 찼으면 대기 상태를 유지한다") {
                val target = program(id = 30L, capacity = 1, enrolledCount = 1, selectionType = ProgramSelectionType.REVIEW)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.PENDING)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndId(30L, 71L) } returns application

                shouldThrow<ExpectedException> { manageService.select(30L, 71L, true) }.statusCode shouldBe HttpStatus.CONFLICT
                application.status shouldBe ProgramApplicationStatus.PENDING
                target.enrolledCount shouldBe 1
            }

            it("출석은 프로그램이 시작된 뒤 확정된 신청자에게 기록한다") {
                val target = program(id = 30L, startAt = LocalDateTime.now(AppTimeZone.KST).minusMinutes(1))
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.PENDING)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndId(30L, 71L) } returns application

                shouldThrow<ExpectedException> { manageService.recordAttendance(30L, 71L, ProgramAttendance.PRESENT) }
                manageService.select(30L, 71L, true)
                manageService.recordAttendance(30L, 71L, ProgramAttendance.PRESENT).attendance shouldBe ProgramAttendance.PRESENT
            }
        }

        describe("프로그램 신청 취소") {
            val upcoming = { LocalDateTime.now(AppTimeZone.KST).plusDays(3) }

            it("신청 내역을 취소 상태로 남기고 확정 인원을 1 줄인다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 20, enrolledCount = 5)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CONFIRMED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application

                val response = cancelService.execute(student, 30L)

                target.enrolledCount shouldBe 4
                response.applied shouldBe false
                response.applicationStatus shouldBe null
                application.status shouldBe ProgramApplicationStatus.CANCELLED
                verify(exactly = 0) { programApplicationRepository.delete(any<ProgramApplicationJpaEntity>()) }
            }

            it("확정 신청을 취소하면 대기자를 신청 순으로 자동 확정한다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 2, enrolledCount = 2)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CONFIRMED)
                val waiting = ProgramApplicationJpaEntity(target, user(id = 2L), ProgramApplicationStatus.WAITLISTED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application
                every {
                    programApplicationRepository.findAllByProgramIdAndStatusOrderByAppliedAtAscIdAsc(
                        30L,
                        ProgramApplicationStatus.WAITLISTED,
                        Limit.of(1),
                    )
                } returns listOf(waiting)

                val response = cancelService.execute(student, 30L)

                waiting.status shouldBe ProgramApplicationStatus.CONFIRMED
                target.enrolledCount shouldBe 2
                response.remainingSeats shouldBe 0
            }

            it("대기자가 없으면 자리가 그대로 비어 있다") {
                val target = program(id = 30L, startAt = upcoming(), capacity = 2, enrolledCount = 2)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CONFIRMED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application

                cancelService.execute(student, 30L).remainingSeats shouldBe 1
            }

            it("검토 대기나 대기 신청을 취소하면 확정 인원은 그대로 유지된다") {
                listOf(ProgramApplicationStatus.PENDING, ProgramApplicationStatus.WAITLISTED).forEach { status ->
                    val target = program(id = 30L, startAt = upcoming(), enrolledCount = 5)
                    val application = ProgramApplicationJpaEntity(target, user(id = 1L), status)
                    every { programRepository.findByIdForUpdate(30L) } returns target
                    every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application

                    cancelService.execute(student, 30L)

                    target.enrolledCount shouldBe 5
                    application.status shouldBe ProgramApplicationStatus.CANCELLED
                }
            }

            it("미선발 신청의 취소를 막고 신청 내역을 보존한다") {
                val target = program(id = 30L, startAt = upcoming(), selectionType = ProgramSelectionType.REVIEW)
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.REJECTED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application

                shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }.statusCode shouldBe HttpStatus.CONFLICT
                application.status shouldBe ProgramApplicationStatus.REJECTED
            }

            it("취소된 프로그램의 신청 기록을 보존한다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = upcoming(), status = ProgramStatus.CANCELLED)

                shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("신청 내역이 없으면 404를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns program(id = 30L, startAt = upcoming())
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns null

                val exception = shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }

            it("이미 취소한 신청을 다시 취소하면 404를 반환한다") {
                val target = program(id = 30L, startAt = upcoming(), enrolledCount = 5)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns
                    ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CANCELLED)

                shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }.statusCode shouldBe HttpStatus.NOT_FOUND
                target.enrolledCount shouldBe 5
            }

            it("이미 시작한 프로그램이면 409를 반환한다") {
                every { programRepository.findByIdForUpdate(30L) } returns
                    program(id = 30L, startAt = LocalDateTime.now(AppTimeZone.KST).minusMinutes(1))

                val exception = shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("신청 마감이 지났으면 프로그램 시작 전이어도 409를 반환한다") {
                val target = program(id = 30L, startAt = upcoming())
                val closedAt = LocalDateTime.now(AppTimeZone.KST).minusHours(1)
                target.update(target.title, target.startAt, target.capacity, ProgramDetails(applicationEndAt = closedAt))
                every { programRepository.findByIdForUpdate(30L) } returns target
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CONFIRMED)
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application

                shouldThrow<ExpectedException> { cancelService.execute(student, 30L) }.statusCode shouldBe HttpStatus.CONFLICT
                application.status shouldBe ProgramApplicationStatus.CONFIRMED
            }

            it("신청 마감 전이면 취소할 수 있다") {
                val target = program(id = 30L, startAt = upcoming(), enrolledCount = 1)
                target.update(target.title, target.startAt, target.capacity, ProgramDetails(applicationEndAt = upcoming().minusDays(1)))
                every { programRepository.findByIdForUpdate(30L) } returns target
                val application = ProgramApplicationJpaEntity(target, user(id = 1L), ProgramApplicationStatus.CONFIRMED)
                every { programApplicationRepository.findByProgramIdAndUserId(30L, 1L) } returns application

                cancelService.execute(student, 30L)

                application.status shouldBe ProgramApplicationStatus.CANCELLED
            }
        }

        describe("정원 변경에 따른 대기자 확정") {
            it("정원을 늘리면 늘어난 자리만큼 대기자를 확정한다") {
                val target = program(id = 30L, capacity = 2, enrolledCount = 2)
                val waiting = ProgramApplicationJpaEntity(target, user(id = 2L), ProgramApplicationStatus.WAITLISTED)
                every { programRepository.findByIdForUpdate(30L) } returns target
                every {
                    programApplicationRepository.findAllByProgramIdAndStatusOrderByAppliedAtAscIdAsc(
                        30L,
                        ProgramApplicationStatus.WAITLISTED,
                        Limit.of(1),
                    )
                } returns listOf(waiting)

                modifyService.execute(30L, request.copy(capacity = 3))

                waiting.status shouldBe ProgramApplicationStatus.CONFIRMED
                target.enrolledCount shouldBe 3
            }
        }

        describe("내 프로그램 신청 현황") {
            val queryMine = QueryMyProgramApplicationsService(programApplicationRepository)
            val target = program(id = 30L, startAt = LocalDateTime.of(2026, 12, 10, 14, 0))

            fun application(
                status: ProgramApplicationStatus,
                attendance: ProgramAttendance? = null,
            ) = ProgramApplicationJpaEntity(target, user(id = 1L), status).also { it.attendance = attendance }

            it("신청 상태와 출석 기록을 학생에게 보이는 상태로 변환한다") {
                every { programApplicationRepository.findAllWithProgramByUserId(1L) } returns
                    listOf(
                        application(ProgramApplicationStatus.PENDING),
                        application(ProgramApplicationStatus.WAITLISTED),
                        application(ProgramApplicationStatus.CONFIRMED),
                        application(ProgramApplicationStatus.REJECTED),
                        application(ProgramApplicationStatus.CANCELLED),
                        application(ProgramApplicationStatus.CONFIRMED, ProgramAttendance.PRESENT),
                        application(ProgramApplicationStatus.CONFIRMED, ProgramAttendance.ABSENT),
                    )

                queryMine.execute(student).map { it.status } shouldBe
                    listOf(
                        MyProgramApplicationStatus.APPLIED,
                        MyProgramApplicationStatus.WAITLISTED,
                        MyProgramApplicationStatus.CONFIRMED,
                        MyProgramApplicationStatus.REJECTED,
                        MyProgramApplicationStatus.CANCELLED,
                        MyProgramApplicationStatus.ATTENDED,
                        MyProgramApplicationStatus.ABSENT,
                    )
            }

            it("프로그램명, 일시, 장소를 함께 내려준다") {
                val withLocation = program(id = 31L, title = "취업 특강", startAt = LocalDateTime.of(2026, 12, 11, 10, 0))
                withLocation.update("취업 특강", withLocation.startAt, 20, ProgramDetails(location = "본관 강당"))
                every { programApplicationRepository.findAllWithProgramByUserId(1L) } returns
                    listOf(ProgramApplicationJpaEntity(withLocation, user(id = 1L), ProgramApplicationStatus.CONFIRMED))

                val response = queryMine.execute(student).single()

                response.programId shouldBe 31L
                response.title shouldBe "취업 특강"
                response.startAt shouldBe LocalDateTime.of(2026, 12, 11, 10, 0)
                response.location shouldBe "본관 강당"
            }

            it("신청 내역이 없으면 빈 목록을 반환한다") {
                every { programApplicationRepository.findAllWithProgramByUserId(1L) } returns emptyList()

                queryMine.execute(student) shouldBe emptyList()
            }
        }
    })
