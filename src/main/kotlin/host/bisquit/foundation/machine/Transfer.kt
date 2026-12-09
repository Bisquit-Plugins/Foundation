package host.bisquit.foundation.machine

import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * Runs [action] in a transaction that is then committed, so what it does is kept. Pass [parent] when already inside a
 * transaction (for example inside a capability's `insert`); with none this opens the thread's root transaction.
 */
inline fun <T> transact(parent: TransactionContext? = null, action: (TransactionContext) -> T): T =
    Transaction.open(parent).use { transaction -> action(transaction).also { transaction.commit() } }

/** Runs [action] in a transaction that is then rolled back: it reports what would happen, and nothing changes. */
inline fun <T> simulate(parent: TransactionContext? = null, action: (TransactionContext) -> T): T =
    Transaction.open(parent).use { transaction -> action(transaction) }
