package com.phoneuse.organism
import org.junit.Assert.*
import org.junit.Test
class AccountSyncKeyTest {
    @Test fun samePairedAccountDerivesSameKey(){
        val token="a".repeat(32);val account="1".repeat(64)
        val a=AccountSyncKey.derive(token,account)
        assertEquals(32,a.size)
        assertArrayEquals(a,AccountSyncKey.derive(token,account))
        assertFalse(a.contentEquals(AccountSyncKey.derive(token,"2".repeat(64))))
        assertFalse(a.contentEquals(AccountSyncKey.derive("b".repeat(32),account)))
    }
}
