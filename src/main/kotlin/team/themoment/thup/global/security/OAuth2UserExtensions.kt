package team.themoment.thup.global.security

import org.springframework.security.oauth2.core.user.OAuth2User
import team.themoment.thup.domain.user.entity.constant.Role

/**
 * 로그인 시 세션에 저장한 OAuth2User의 "id" 속성(DB 사용자 ID)을 꺼낸다.
 */
val OAuth2User.userId: Long
    get() = (getAttribute<Any>("id") as Number).toLong()

/** 승인된 관리자인지 여부. `/api/admin` 접근 권한과 같은 기준을 쓴다. */
val OAuth2User.isAdmin: Boolean
    get() = authorities.any { it.authority == Role.ADMIN.authority }
