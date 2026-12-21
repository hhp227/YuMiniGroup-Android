package com.hhp227.yu_minigroup.app;

public interface EndPoint {
    // 영남대 LMS URL (서버 폐쇄 — 아래 TIMETABLE만 남아 있다)
    String BASE_URL = "http://lms.yu.ac.kr";
    String TIMETABLE = BASE_URL + "/ilos/st/main/pop_academic_timetable_form.acl";

    // Firebase Storage 공개 다운로드 URL (google-services.json의 storage_bucket과 일치해야 한다)
    String STORAGE_BASE_URL = "https://firebasestorage.googleapis.com/v0/b/yuminigroup.appspot.com/o/";

    // 프로필 이미지 저장 경로. USER_IMAGE가 이 경로를 URL로 조립하므로 둘을 함께 바꿔야 한다.
    String STORAGE_PROFILE_IMAGE_PATH = "profile_images";

    // 영남대 통합로그인(SSO) — 재학생 검증 용도로만 사용하며, 쿠키 저장 키(uid)로도 쓴다
    String LOGIN = "https://login.yu.ac.kr/sso/login_process.jsp";
    String LOGIN_REFERER = "https://login.yu.ac.kr/sso/login.jsp";

    // 영남대 종합정보시스템 — 처음 로그인할 때 한 번 이름·학과·학년·이메일과 증명사진을 가져온다 (SSO와 세션이 따로라 따로 로그인한다)
    String YU_PORTAL = "https://std.yu.ac.kr/std5";
    String YU_PORTAL_LOGIN = YU_PORTAL + "/com/admn/user/findAdmnLoginCheckN_L_S.do";
    String YU_PORTAL_USER_INFO = YU_PORTAL + "/com/admn/user/findUserInfoInq.do";
    String YU_PORTAL_STUDENT_INFO = YU_PORTAL + "/uni/cmmn/info/findStdInfoWithPhoto.do";
    String YU_PORTAL_CONTACT_INFO = YU_PORTAL + "/uni/sreg/cmmn/findInfoAddr.do";
    String YU_PORTAL_PHOTO = YU_PORTAL + "/uni/cmmn/info/findStdPht.do?phtFg=1";
    // 경로가 uid로 정해지므로 조회 없이 URL을 조립할 수 있다 (STORAGE_PROFILE_IMAGE_PATH와 짝을 이룬다).
    String USER_IMAGE = STORAGE_BASE_URL + "profile_images%2F{UID}.jpg?alt=media";

    // 학교 URL
    String URL_YU = "https://www.yu.ac.kr";
    String URL_YU_MOBILE = "http://m.yu.ac.kr";
    String URL_YU_NOTICE = URL_YU + "/main/intro/yu-news.do?mode={MODE}";
    String URL_YU_LIBRARY_SEAT = "https://slib.yu.ac.kr";
    String URL_YU_LIBRARY_SEAT_ROOMS = URL_YU_LIBRARY_SEAT + "/Clicker/GetClickerReadingRooms";
    String URL_YU_LIBRARY_SEAT_DETAIL = URL_YU_LIBRARY_SEAT + "/clicker/UserSeat/{ID}";
    String URL_YU_SHUTTLE_BUS = "https://hcms.yu.ac.kr/main/life/information-on-the-school-bus.do";
    // 학사일정 (homep.yu.ac.kr XML은 응답 없음 — 학교 홈페이지 학사일정 표 화면을 쓴다)
    String URL_SCHEDULE = URL_YU + "/main/bachelor/calendar.do?mode=table&srYear={YEAR}";

    // 유튜브 API
    String URL_YOUTUBE_API = "https://www.googleapis.com/youtube/v3/search";
}
