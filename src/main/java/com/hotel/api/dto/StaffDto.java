package com.hotel.api.dto;

import com.hotel.staff.Role;
import com.hotel.staff.Staff;

import java.util.List;

/**
 * A staff member and what they may do (the frontend uses this to show only allowed menu items).
 */
public record StaffDto(String id, String name, String role, List<String> permissions) {

    public static StaffDto from(Staff staff) {
        List<String> permissions = staff.role().permissions().stream().map(Role.Permission::name).sorted().toList();
        return new StaffDto(staff.id().value(), staff.name(), staff.role().name(), permissions);
    }
}
