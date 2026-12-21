package team.themoment.thup.domain.program.repository

import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus

interface ProgramApplicationRepository : JpaRepository<ProgramApplicationJpaEntity, Long> {
    fun existsByProgramId(programId: Long): Boolean

    fun findByProgramIdAndUserId(
        programId: Long,
        userId: Long,
    ): ProgramApplicationJpaEntity?

    // 취소한 신청은 신청 인원에 포함하지 않는다
    fun countByProgramIdAndStatusNot(
        programId: Long,
        status: ProgramApplicationStatus,
    ): Long

    // 대기 순서는 신청 일시 순이다
    fun findAllByProgramIdAndStatusOrderByAppliedAtAscIdAsc(
        programId: Long,
        status: ProgramApplicationStatus,
        limit: Limit,
    ): List<ProgramApplicationJpaEntity>

    fun findByProgramIdAndId(
        programId: Long,
        id: Long,
    ): ProgramApplicationJpaEntity?

    // 취소한 신청은 신청하지 않은 것으로 본다
    @Query(
        "select pa from ProgramApplicationJpaEntity pa " +
            "where pa.user.id = :userId and pa.program.id in :programIds and pa.status <> " +
            "team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus.CANCELLED",
    )
    fun findAllByUserIdAndProgramIdIn(
        @Param("userId") userId: Long,
        @Param("programIds") programIds: List<Long>,
    ): List<ProgramApplicationJpaEntity>

    @Query(
        "select pa from ProgramApplicationJpaEntity pa join fetch pa.user " +
            "where pa.program.id = :programId and pa.status <> " +
            "team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus.CANCELLED " +
            "order by pa.appliedAt asc, pa.id asc",
    )
    fun findAllWithUserByProgramId(
        @Param("programId") programId: Long,
    ): List<ProgramApplicationJpaEntity>

    @Query(
        "select pa.program.id as programId, count(pa) as applicantCount from ProgramApplicationJpaEntity pa " +
            "where pa.program.id in :programIds and pa.status <> " +
            "team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus.CANCELLED " +
            "group by pa.program.id",
    )
    fun countApplicantsByProgramIds(
        @Param("programIds") programIds: List<Long>,
    ): List<ApplicantCount>

    // 취소한 신청도 내 신청 현황에는 기록으로 남는다
    @Query(
        "select pa from ProgramApplicationJpaEntity pa join fetch pa.program " +
            "where pa.user.id = :userId order by pa.appliedAt desc, pa.id desc",
    )
    fun findAllWithProgramByUserId(
        @Param("userId") userId: Long,
    ): List<ProgramApplicationJpaEntity>

    @Query(
        "select pa from ProgramApplicationJpaEntity pa join fetch pa.program p " +
            "where pa.user.id = :userId and pa.attendance is not null order by p.startAt desc, pa.id desc",
    )
    fun findAttendanceHistory(
        @Param("userId") userId: Long,
    ): List<ProgramApplicationJpaEntity>

    interface ApplicantCount {
        val programId: Long
        val applicantCount: Long
    }
}
