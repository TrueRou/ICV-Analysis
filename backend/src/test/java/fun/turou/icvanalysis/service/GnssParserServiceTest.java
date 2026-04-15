package fun.turou.icvanalysis.service;

import fun.turou.icvanalysis.entity.GnssData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GNSS解析服务测试
 *
 * @author hby
 * @since 2026-04-14
 */
@SpringBootTest
public class GnssParserServiceTest {

    @Autowired
    private IGnssParserService gnssParserService;

    @Test
    void testParseLine() {
        // 测试数据行
        String line = "2025-09-12T16:56:46.400000（时间戳）,$GPCHC（报文头）,2383（GPS周）,464224.400（GPS时间）,13.38（航向角）,-0.05（俯仰角）,1.33（横滚角）,0.050（陀螺X轴）,-0.030（陀螺Y轴）,0.000（陀螺Z轴）,-0.022800（加速度X轴）,0.016400（加速度Y轴）,0.995900（加速度Z轴）,29.549742（纬度）,106.354816（经度）,310.67（高度）,-0.005（东向速度）,-0.007（北向速度）,0.005（天向速度）,0.008（车辆速度）,28（主天线卫星数）,37（副天线卫星数）,61（系统/卫星状态）,0（差分延时）";

        GnssData data = gnssParserService.parseLine(line);

        assertNotNull(data);
        assertEquals("$GPCHC", data.getHeader());
        assertEquals(2383, data.getGpsWeek());
        assertEquals(464224.400, data.getGpsTime(), 0.001);
        assertEquals(13.38, data.getHeading(), 0.01);
        assertEquals(-0.05, data.getPitch(), 0.01);
        assertEquals(1.33, data.getRoll(), 0.01);
        assertEquals(29.549742, data.getLatitude(), 0.000001);
        assertEquals(106.354816, data.getLongitude(), 0.000001);
        assertEquals(310.67, data.getAltitude(), 0.01);
        assertEquals(28, data.getNsv1());
        assertEquals(37, data.getNsv2());
        assertEquals(61, data.getStatus());
        assertEquals(0, data.getAge());
    }

    @Test
    void testParseFile() throws Exception {
        // 测试解析实际文件
        Path filePath = Paths.get("F:/0MyProject/新-实训二/parsed_gnss_data.txt");
        
        List<GnssData> dataList = gnssParserService.parseFile(filePath);

        assertNotNull(dataList);
        assertFalse(dataList.isEmpty());
        
        // 验证第一条数据
        GnssData firstData = dataList.get(0);
        assertNotNull(firstData);
        assertEquals("$GPCHC", firstData.getHeader());
        assertNotNull(firstData.getTimestamp());
        assertNotNull(firstData.getLatitude());
        assertNotNull(firstData.getLongitude());
        
        System.out.println("成功解析 " + dataList.size() + " 条GNSS数据");
        System.out.println("第一条数据: " + firstData);
    }

}
