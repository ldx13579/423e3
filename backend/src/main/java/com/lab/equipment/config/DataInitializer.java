package com.lab.equipment.config;

import com.lab.equipment.entity.Role;
import com.lab.equipment.entity.User;
import com.lab.equipment.repository.RoleRepository;
import com.lab.equipment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
public class DataInitializer implements CommandLineRunner {
    
    @Autowired
    private RoleRepository roleRepository;
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Override
    public void run(String... args) {
        initRoles();
        initAdminUser();
    }
    
    private void initRoles() {
        if (roleRepository.count() == 0) {
            Role adminRole = new Role();
            adminRole.setName("ADMIN");
            adminRole.setDescription("系统管理员，拥有所有权限");
            roleRepository.save(adminRole);
            
            Role managerRole = new Role();
            managerRole.setName("MANAGER");
            managerRole.setDescription("设备管理员，负责设备管理和审批");
            roleRepository.save(managerRole);
            
            Role userRole = new Role();
            userRole.setName("USER");
            userRole.setDescription("普通用户，可以预约和使用设备");
            roleRepository.save(userRole);
            
            System.out.println("角色初始化完成");
        }
    }
    
    private void initAdminUser() {
        if (!userRepository.existsByUsername("admin")) {
            User admin = new User();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setName("系统管理员");
            admin.setEmail("admin@example.com");
            admin.setPhone("13800138000");
            
            Set<Role> roles = new HashSet<>();
            roleRepository.findByName("ADMIN").ifPresent(roles::add);
            roleRepository.findByName("MANAGER").ifPresent(roles::add);
            admin.setRoles(roles);
            
            userRepository.save(admin);
            System.out.println("管理员用户初始化完成，用户名: admin, 密码: admin123");
        }
        
        if (!userRepository.existsByUsername("manager")) {
            User manager = new User();
            manager.setUsername("manager");
            manager.setPassword(passwordEncoder.encode("manager123"));
            manager.setName("设备管理员");
            manager.setEmail("manager@example.com");
            manager.setPhone("13800138001");
            
            Set<Role> roles = new HashSet<>();
            roleRepository.findByName("MANAGER").ifPresent(roles::add);
            manager.setRoles(roles);
            
            userRepository.save(manager);
            System.out.println("设备管理员用户初始化完成，用户名: manager, 密码: manager123");
        }
        
        if (!userRepository.existsByUsername("user")) {
            User user = new User();
            user.setUsername("user");
            user.setPassword(passwordEncoder.encode("user123"));
            user.setName("普通用户");
            user.setEmail("user@example.com");
            user.setPhone("13800138002");
            
            Set<Role> roles = new HashSet<>();
            roleRepository.findByName("USER").ifPresent(roles::add);
            user.setRoles(roles);
            
            userRepository.save(user);
            System.out.println("普通用户初始化完成，用户名: user, 密码: user123");
        }
    }
}
