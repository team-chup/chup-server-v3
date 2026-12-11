package team.themoment.thup.domain.program.repository

import org.springframework.data.jpa.repository.JpaRepository
import team.themoment.thup.domain.program.entity.ProgramAttachmentJpaEntity

interface ProgramAttachmentRepository : JpaRepository<ProgramAttachmentJpaEntity, Long> {
    fun findAllByProgramIdOrderByIdAsc(programId: Long): List<ProgramAttachmentJpaEntity>

    fun findByProgramIdAndId(
        programId: Long,
        id: Long,
    ): ProgramAttachmentJpaEntity?
}
