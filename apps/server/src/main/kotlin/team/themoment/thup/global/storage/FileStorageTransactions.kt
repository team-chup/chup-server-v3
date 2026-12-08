package team.themoment.thup.global.storage

import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

/** 커밋된 뒤에 파일을 지운다. 롤백되면 DB가 계속 가리키는 파일이므로 남겨 둔다. 트랜잭션 안에서만 호출한다. */
fun FileStorageService.deleteAfterCommit(storageKey: String) {
    TransactionSynchronizationManager.registerSynchronization(
        object : TransactionSynchronization {
            override fun afterCommit() = delete(storageKey)
        },
    )
}

/** 롤백되면 이번 트랜잭션에서 새로 저장한 파일을 지운다. 트랜잭션 안에서만 호출한다. */
fun FileStorageService.deleteOnRollback(storageKey: String) {
    TransactionSynchronizationManager.registerSynchronization(
        object : TransactionSynchronization {
            override fun afterCompletion(status: Int) {
                // 커밋 여부를 알 수 없으면(STATUS_UNKNOWN) DB가 가리키는 파일일 수 있어 지우지 않는다
                if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                    delete(storageKey)
                }
            }
        },
    )
}
