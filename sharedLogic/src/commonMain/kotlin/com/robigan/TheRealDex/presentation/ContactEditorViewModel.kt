package com.robigan.TheRealDex.presentation

import com.robigan.TheRealDex.data.ContactInput
import com.robigan.TheRealDex.data.DexRepository
import com.robigan.TheRealDex.domain.BusinessCardParser
import com.robigan.TheRealDex.model.EmailAddress
import com.robigan.TheRealDex.model.PhoneNumber
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

/** Add / edit contact form and business-card prefill (FR-026, FR-070…FR-073). */
class ContactEditorViewModel(private val repository: DexRepository) : ViewModel() {
    val groups: StateFlow<List<GroupOption>> = repository.snapshot().map { snap ->
        snap.groups.map { GroupOption(it.id, it.name) }
    }.toState(emptyList())

    suspend fun load(contactId: String): ContactInput? = repository.contactInput(contactId)

    /** Creates the contact when [contactId] is null. Returns the contact's id. */
    suspend fun save(contactId: String?, input: ContactInput): String {
        if (contactId == null) return repository.createContact(input)
        repository.updateContact(contactId, input)
        return contactId
    }

    suspend fun delete(contactId: String) = repository.deleteContact(contactId)

    fun fromBusinessCard(lines: List<String>): ContactInput {
        val card = BusinessCardParser.parse(lines)
        return ContactInput(
            name = card.name,
            role = card.role.orEmpty(),
            company = card.company.orEmpty(),
            phoneNumbers = card.phones.map { PhoneNumber(CARD_LABEL, it) },
            emailAddresses = card.emails.map { EmailAddress(CARD_LABEL, it) },
        )
    }

    private companion object {
        /** A business card's numbers and addresses are work ones. */
        const val CARD_LABEL = "work"
    }
}
