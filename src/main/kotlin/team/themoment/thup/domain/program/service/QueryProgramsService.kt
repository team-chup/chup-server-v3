package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.storage.FileDownload

@Service
class QueryProgramsService(
    private val programRepository: ProgramRepository,
    private val applications: ProgramApplicationRepository,
    private val attachments: ProgramAttachments,
) {
    @Transactional(readOnly = true)
    fun execute(): List<ProgramResponse> {
        val programs = programRepository.findAllByOrderByStartAtDesc()
        if (programs.isEmpty()) return emptyList()
        val counts =
            applications
                .countApplicantsByProgramIds(programs.mapNotNull { it.id })
                .associate { it.programId to it.applicantCount }
        return programs.map { ProgramResponse.from(it, counts[it.id] ?: 0) }
    }

    @Transactional(readOnly = true)
    fun queryDetail(programId: Long): ProgramResponse {
        val program =
            programRepository.findByIdOrNull(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        return ProgramResponse.from(
            program,
            applications.countByProgramIdAndStatusNot(programId, ProgramApplicationStatus.CANCELLED),
            attachments.query(programId),
        )
    }

    @Transactional(readOnly = true)
    fun queryStudentDetail(
        programId: Long,
        userId: Long,
    ): StudentProgramResponse {
        val program =
            programRepository.findByIdOrNull(programId)?.takeUnless { it.status == ProgramStatus.CANCELLED }
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        val application = applications.findByProgramIdAndUserId(programId, userId)
        // 취소한 신청은 신청하지 않은 것으로 본다
        val applicationStatus = application?.status?.takeUnless { it == ProgramApplicationStatus.CANCELLED }
        return StudentProgramResponse.from(program, applicationStatus, attachments.query(programId))
    }

    @Transactional(readOnly = true)
    fun downloadAttachment(
        programId: Long,
        fileId: Long,
        admin: Boolean,
    ): FileDownload {
        if (!admin) {
            val program = programRepository.findByIdOrNull(programId)
            if (program == null || program.status == ProgramStatus.CANCELLED) {
                throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
            }
        }
        return attachments.download(programId, fileId)
    }
}
