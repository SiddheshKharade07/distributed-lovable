package com.hnkharade.distributed_lovable.account_service.service.impl;

import com.hnkharade.distributed_lovable.account_service.dto.auth.UserProfileResponse;
import com.hnkharade.distributed_lovable.account_service.entity.User;
import com.hnkharade.distributed_lovable.account_service.repository.UserRepository;
import com.hnkharade.distributed_lovable.account_service.service.UserService;
import com.hnkharade.distributed_lovable.common_lib.error.ResourceNotFoundException;
import com.hnkharade.distributed_lovable.common_lib.security.JwtUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService, UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserProfileResponse getProfile(Long userId) {
        return null;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username).orElseThrow(() ->
                new UsernameNotFoundException("User not found: " + username));

        return new JwtUserPrincipal(
                user.getId(),
                user.getName(),
                user.getUsername(),
                user.getPassword(),
                new ArrayList<>()
        );
    }
}
