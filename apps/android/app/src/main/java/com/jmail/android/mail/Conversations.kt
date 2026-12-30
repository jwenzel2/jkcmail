package com.jmail.android.mail

data class Participant(val name: String?, val address: String)

/** "Alice, me, Bob": who wrote in a conversation, for its list row. */
fun participantNames(participants: List<Participant>, selfEmail: String): String =
    participants
        .map { if (isSelf(it.address, selfEmail)) "me" else it.name?.trim().orEmpty().ifBlank { it.address } }
        .filter { it.isNotBlank() }
        .joinToString(", ")

/** What a conversation's list row covers: its messages in the folder, oldest first, and its full size. */
data class ThreadRow(val uids: List<Int>, val count: Int)

/** The row once [removed] have left the folder, or null when none of its messages are left there. */
fun ThreadRow.without(removed: Set<Int>): ThreadRow? {
    val rest = uids.filterNot { it in removed }
    if (rest.isEmpty()) return null
    return ThreadRow(rest, count - (uids.size - rest.size))
}

/** Who a reply goes to: the sender, or for your own message the people you wrote to. */
fun replyRecipients(from: String, to: List<String>, selfEmail: String): String {
    if (!isSelf(from, selfEmail)) return from
    return to.filter { it.isNotBlank() }.joinToString(", ").ifBlank { from }
}

private fun isSelf(address: String, selfEmail: String): Boolean =
    selfEmail.isNotBlank() && address.equals(selfEmail, ignoreCase = true)
