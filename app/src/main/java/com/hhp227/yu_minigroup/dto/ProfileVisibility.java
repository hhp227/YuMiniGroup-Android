package com.hhp227.yu_minigroup.dto;

/**
 * 다른 멤버에게 학과와 학번을 보여줄지에 대한 설정. Users/{uid}에 저장하고, 저장한 적이 없으면 공개로 본다.
 */
public class ProfileVisibility {
    public static final String DEPARTMENT_PUBLIC = "departmentPublic";

    public static final String USER_NUMBER_PUBLIC = "userNumberPublic";

    private final boolean departmentPublic;

    private final boolean userNumberPublic;

    public ProfileVisibility(boolean departmentPublic, boolean userNumberPublic) {
        this.departmentPublic = departmentPublic;
        this.userNumberPublic = userNumberPublic;
    }

    public boolean isDepartmentPublic() {
        return departmentPublic;
    }

    public boolean isUserNumberPublic() {
        return userNumberPublic;
    }
}
