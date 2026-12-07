package com.ttandev.wenttoschool.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicParsersTest {
    @Test
    fun testGradesParserDualScoreAndSummary() {
        val html = """
            <table>
              <tr><td colspan="13">学年学期：2025-2026学年第一学期</td></tr>
              <tr><td>序号</td><td>课程</td></tr>
              <tr>
                <td>1</td><td>[030207]检测与转换技术</td><td>3.0</td><td>48</td>
                <td>专业课/必修课</td><td>初修</td><td>考试</td><td>初修取得</td>
                <td>88.5</td><td>3.0</td><td>3.85</td><td>11.55</td><td></td>
              </tr>
              <tr>
                <td>2</td><td>[010002]体育</td><td>1.0</td><td>32</td>
                <td>公共课/必修课</td><td>初修</td><td>考查</td><td>初修取得</td>
                <td>良好</td><td>1.0</td><td>3.50</td><td>3.50</td><td></td>
              </tr>
              <tr>
                <td>合计</td><td>2</td><td>4.0</td><td>4.0</td><td>7.35</td><td>15.05</td><td>3.76</td><td>86.8</td><td>87.6</td>
              </tr>
            </table>
        """.trimIndent()

        val grades = JwxtGradesParser.parse(html)
        assertEquals(1, grades.terms.size)
        assertEquals("2025-2026学年第一学期", grades.terms[0].name)
        assertEquals(2, grades.allCourses.size)
        assertEquals("030207", grades.allCourses[0].code)
        assertEquals("88.5", grades.allCourses[0].displayScore)
        assertEquals("良好", grades.allCourses[1].displayScore)
        assertEquals(85.0, grades.allCourses[1].scoreValue)
        assertEquals(3.76, grades.primarySummary!!.gpa, 0.001)
        assertEquals(87.6, grades.primarySummary!!.weighted, 0.001)
    }

    @Test
    fun testExamsParserLocationDedupAndSeat() {
        val html = """
            <table>
              <tr><th>课程</th><th>学分</th><th>考试时间</th><th>考试地点</th><th>座位号</th></tr>
              <tr>
                <td>[060250]思想道德与法治</td>
                <td>3.0</td>
                <td>2026-01-13(19周 星期二)10:30-12:00</td>
                <td>主校区 马克思主义学院楼 马克思主义学院楼104</td>
                <td>**</td>
              </tr>
              <tr>
                <td>[030101]高等数学</td>
                <td>4.0</td>
                <td>待定时间</td>
                <td>主校区 教学楼A 201</td>
                <td>18</td>
              </tr>
            </table>
        """.trimIndent()

        val round = JwxtExamsParser.parse(html, "20250", "01", "期末考试")
        assertEquals(2, round.entries.size)

        val e1 = round.entries[0]
        assertEquals("060250", e1.courseCode)
        assertEquals("思想道德与法治", e1.courseName)
        assertEquals("主校区·马克思主义学院楼·104", e1.formattedLocation)
        assertNull(e1.seat)
        assertFalse(e1.timeParseFailed)
        assertEquals("2026-01-13 周二 10:30–12:00", e1.formattedTimeLine)

        val e2 = round.entries[1]
        assertTrue(e2.timeParseFailed)
        assertEquals("待定时间", e2.formattedTimeLine)
        assertEquals("18", e2.seat)
    }

    @Test(expected = JwxtExamsParser.ParseException.EmptyResponse::class)
    fun testExamsParserZeroBytesThrowsEmptyResponse() {
        JwxtExamsParser.parse(ByteArray(0), "20250", "01", "期末")
    }

    @Test
    fun testKingoDesDeterministic() {
        val encrypted = KingoDES.encrypt("hello", "testkey")
        assertTrue(encrypted.isNotEmpty())
        assertEquals(encrypted, KingoDES.encrypt("hello", "testkey"))
    }
}
