package com.lostnfound.api.listing;

import com.lostnfound.api.user.User;
import com.lostnfound.api.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DatabaseAuthenticatedUserLookupTest {

    private UserRepository userRepository;
    private DatabaseAuthenticatedUserLookup userLookup;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userLookup = new DatabaseAuthenticatedUserLookup(userRepository);
    }

    @Test
    void returnsDatabaseUserIdForRegisteredUser() {
        UUID authUserId = UUID.randomUUID();

        User user = new User(
                1L,
                "testuser",
                "test@example.com",
                "Test User",
                authUserId
        );

        when(userRepository.findByAuthUserId(authUserId))
                .thenReturn(user);

        Long result = userLookup.findDatabaseUserId(authUserId);

        assertEquals(1L, result);
        verify(userRepository).findByAuthUserId(authUserId);
    }

    @Test
    void returnsNullForUnregisteredUser() {
        UUID authUserId = UUID.randomUUID();

        when(userRepository.findByAuthUserId(authUserId))
                .thenReturn(null);

        Long result = userLookup.findDatabaseUserId(authUserId);

        assertNull(result);
        verify(userRepository).findByAuthUserId(authUserId);
    }
}
