# -*- coding: utf-8 -*-
"""茂健校园 - 广东茂名健康职业学院强智教务适配层（Chaquopy 调用入口）。

对外接口与原项目保持一致：
    fetch_schedule(account, password, year, term, want_term_start) -> JSON 字符串

JSON 结构与 Kotlin 侧 ScheduleRepository.parseBridgeJson 对齐：
    username / class_name / year / term / term_start / updated_at / courses[]
    courses[]: course / place / teacher / campus / week_day / section /
               weeks_arr / weeks_text

说明：本校教务为湖南强智「教务一体化系统」（/jsxsd），非新版正方，
因此不再使用 vendor 里的 school_sdk，改用纯标准库实现，避免 SDK 依赖。
"""
import base64
import json
import re
import time
import urllib.parse
import urllib.request
import http.cookiejar

# 教务系统地址（校内公网入口）
HOST = "14.215.239.114:6380"
BASE = "http://" + HOST
UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/120.0 Safari/537.36")

# 会话按账号缓存，进程内复用（避免每次同步都重新登录）
_SESSION_CACHE = {}
_USER_CACHE = {}

# 本校作息：每天 12 节，每 2 节为一大节（01-02 / 03-04 / ... / 11-12）。
# 课程节次由课表页面直接给出；实际时间以 Kotlin defaultPeriodTimes() 为准。
PERIODS = 12

# ---------------------------------------------------------------- 登录


def _enc(text):
    """强智前端 encodeInp：标准 Base64。"""
    return base64.b64encode(text.encode("utf-8")).decode("ascii")


def _new_session():
    jar = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
    opener.addheaders = [("User-Agent", UA)]
    return opener


def _invalidate(account):
    _SESSION_CACHE.pop(account, None)


def get_session(account, password):
    """登录并缓存会话；会话失效时调用方 _invalidate 后重登。"""
    opener = _SESSION_CACHE.get(account)
    if opener is not None:
        return opener
    opener = _new_session()
    # 先取登录页建立 cookie
    opener.open(BASE + "/jsxsd/", timeout=20).read()
    encoded = _enc(account) + "%%%" + _enc(password)
    data = urllib.parse.urlencode({
        "loginMethod": "LoginToXk",
        "userAccount": _enc(account),
        "userPassword": "",
        "encoded": encoded,
    }).encode("ascii")
    resp = opener.open(
        urllib.request.Request(BASE + "/jsxsd/xk/LoginToXk", data=data), timeout=20)
    final_url = resp.geturl()
    resp.read()
    # 登录成功会跳转到框架页 xsMainV.htmlx；失败则停留在登录页
    ok = ("xsMainV" in final_url) or (
        "framework" in final_url and "LoginToXk" not in final_url)
    if not ok:
        _invalidate(account)
        raise RuntimeError("教务登录失败，请检查学号和密码是否正确")
    _SESSION_CACHE[account] = opener
    return opener


# ---------------------------------------------------------------- 解析


def _decode(raw):
    for enc in ("utf-8", "gbk", "gb18030"):
        try:
            return raw.decode(enc)
        except Exception:
            pass
    return raw.decode("utf-8", "replace")


# 课表单元格：id="32位十六进制-星期-节位" class="kbcontent1|kbcontent"
_CELL_RE = re.compile(
    r'<div id="([0-9A-Fa-f]{32})-(\d)-(\d)"[^>]*class="(kbcontent1|kbcontent)"[^>]*>')
# 捕获完整 <font ...>文本</font>（title 属性用于判断字段类型）
_FONT_RE = re.compile(r"(<font\b[^>]*>)(.*?)</font>", re.S)
_TAG_RE = re.compile(r"<[^>]+>")


def _text(fragment):
    return re.sub(r"\s+", " ", _TAG_RE.sub("", fragment)).strip()


def _font_parts(found):
    """findall 每组是 (attrs, inner)。"""
    if isinstance(found, tuple):
        attrs, inner = found
        return attrs, _text(inner)
    return "", _text(found)


def _parse_weeks(text):
    """'1-3,6-18(周)' -> [1,2,3,6,...,18]。"""
    out = set()
    body = text.split("(")[0]
    for part in body.split(","):
        part = part.strip()
        if not part:
            continue
        m = re.match(r"(\d+)\s*-\s*(\d+)", part)
        if m:
            a, b = int(m.group(1)), int(m.group(2))
            if 0 < a <= b <= 60:
                out.update(range(a, b + 1))
        elif part.isdigit():
            out.add(int(part))
    return sorted(out)


def _parse_section(text):
    """'[01-02节]' -> '01-02'；无节次返回 None。"""
    m = re.search(r"\[\s*(\d{1,2})\s*-\s*(\d{1,2})\s*节\s*\]", text)
    if m:
        a, b = int(m.group(1)), int(m.group(2))
        if 1 <= a <= PERIODS and 1 <= b <= PERIODS:
            return "%02d-%02d" % (a, b)
    return None


def _split_cell(html):
    marks = list(_CELL_RE.finditer(html))
    cells = []
    for i, m in enumerate(marks):
        end = marks[i + 1].start() if i + 1 < len(marks) else len(html)
        cells.append((int(m.group(2)), html[m.end():end]))
    return cells


def _parse_schedule(html):
    courses = []
    class_name = ""
    m = re.search(r"班级[：:]\s*([^<\s]+)", html)
    if m:
        class_name = m.group(1).strip()
    for day, content in _split_cell(html):
        blocks = re.split(r"-{6,}", content)
        for b in blocks:
            fonts = _FONT_RE.findall(b)
            if not fonts:
                continue
            parsed = [_font_parts(f) for f in fonts]
            texts = [t for _, t in parsed if t]
            if not texts:
                continue
            name = texts[0]
            weeks_text, place, teacher = "", "", ""
            for attrs, txt in parsed:
                if "周次(节次)" in attrs:
                    weeks_text = txt
                if "title='教室'" in attrs or 'title="教室"' in attrs:
                    place = txt
                if "title='教师'" in attrs or 'title="教师"' in attrs:
                    teacher = txt
            # kbcontent1 是无节次的简版预览，跳过，只取带 [xx-yy节] 的详情单元格
            section = _parse_section(weeks_text) or _parse_section(content)
            if section is None:
                continue
            weeks = _parse_weeks(weeks_text)
            if not weeks or not name:
                continue
            courses.append({
                "course": name,
                "place": place,
                "teacher": teacher,
                "campus": "",
                "week_day": day,
                "section": section,
                "weeks_arr": weeks,
                "weeks_text": weeks_text,
            })
    return courses, class_name


# ---------------------------------------------------------------- 对外接口


def fetch_schedule(account, password, year, term, want_term_start=False):
    """登录强智教务并抓取指定学期的学生理论课表。"""
    if not account or not password:
        raise ValueError("账号和密码不能为空")
    _USER_CACHE[account] = {"password": password}

    def load():
        opener = get_session(account, password)
        xnxqid = "%d-%d-%d" % (int(year), int(year) + 1, int(term))
        url = BASE + "/jsxsd/xskb/xskb_list.do?" + urllib.parse.urlencode({"xnxq01id": xnxqid})
        return _decode(opener.open(url, timeout=25).read())

    try:
        html = load()
    except Exception:
        # 会话可能已过期：清掉重登一次
        _invalidate(account)
        html = load()
    if "学期理论课表" not in html:
        _invalidate(account)
        html = load()

    courses, class_name = _parse_schedule(html)
    if not courses:
        raise RuntimeError("该学期暂无课表数据")

    return json.dumps({
        "username": "",
        "class_name": class_name,
        "year": int(year),
        "term": int(term),
        "term_start": "",  # 强智课表页未暴露校历开学日，用户可在设置里手动指定
        "updated_at": int(time.time() * 1000),
        "courses": courses,
    }, ensure_ascii=False)
