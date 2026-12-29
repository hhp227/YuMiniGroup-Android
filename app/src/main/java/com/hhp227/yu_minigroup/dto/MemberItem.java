package com.hhp227.yu_minigroup.dto;

public class MemberItem {
    public String uid, name, value, stuNum, dept, div, regDate;

    // 가입 신청 후 승인을 기다리는 멤버 (Groups/{key}/members 값이 false)
    public boolean pending;

    public MemberItem(String uid, String name, String value) {
        this.uid = uid;
        this.name = name;
        this.value = value;
    }

    public MemberItem(String uid, String name, String value, String stuNum, String dept, String div, String regDate) {
        this.uid = uid;
        this.name = name;
        this.value = value;
        this.stuNum = stuNum;
        this.dept = dept;
        this.div = div;
        this.regDate = regDate;
    }

    // 학과와 입학년도 중 있는 것만 잇는다 (예: 컴퓨터학부 · 21학번)
    public String getSchoolInfo() {
        boolean hasDept = dept != null && !dept.isEmpty();
        return hasDept && stuNum != null ? dept + " · " + stuNum : hasDept ? dept : stuNum;
    }
}
