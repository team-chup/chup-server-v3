package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.dto.ProgramWriteRequest
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.program.util.ProgramInputValidator

@Service
class ModifyProgramService(
    private val programRepository: ProgramRepository,
    private val applications: ProgramApplicationRepository,
    private val attachments: ProgramAttachments,
    private val enrollment: ProgramEnrollment,
) {
    @Transactional
    fun execute(
        programId: Long,
        request: ProgramWriteRequest,
        files: List<MultipartFile> = emptyList(),
    ): ProgramResponse {
        // 수정 중에 신청이 들어와 정원보다 신청 인원이 많아지지 않도록 신청과 같은 잠금을 건다
        val program =
            programRepository.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val input = ProgramInputValidator.validate(request.title, request.startAt, request.capacity, program.enrolledCount)
        val details = request.details(input.startAt, program.details)
        val applicantCount = applications.countByProgramIdAndStatusNot(programId, ProgramApplicationStatus.CANCELLED)
        if (request.selectionType != null && request.selectionType != program.selectionType) {
            throw ExpectedException("등록된 프로그램의 선발 방식은 변경할 수 없습니다.", HttpStatus.CONFLICT)
        }
        program.update(input.title, input.startAt, input.capacity, details)
        // 정원이 늘어 생긴 자리는 대기 신청자에게 넘긴다
        enrollment.promoteWaitlisted(program)

        val savedAttachments = attachments.replace(program, request.removeAttachmentIds, files)
        return ProgramResponse.from(program, applicantCount, savedAttachments)
    }
}
