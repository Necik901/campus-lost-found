package com.campus.lostfound.config;

import com.campus.lostfound.domain.entity.User;
import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.domain.enums.UserRole;
import com.campus.lostfound.dto.ItemDtos;
import com.campus.lostfound.dto.OrderDtos;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.service.ItemService;
import com.campus.lostfound.service.OrderService;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 演示数据初始化：账号、物品信息、若干待审核订单。
 *
 * <p>生产环境通过 {@code lostfound.demo-data=false} 关闭。</p>
 */
@Component
@ConditionalOnProperty(name = "lostfound.demo-data", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final ItemService itemService;
    private final OrderService orderService;

    public DataInitializer(UserRepository userRepository, ItemService itemService, OrderService orderService) {
        this.userRepository = userRepository;
        this.itemService = itemService;
        this.orderService = orderService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        User admin = createUser("admin", "admin123", "系统管理员", "T0001", UserRole.ADMIN);
        User zhangsan = createUser("zhangsan", "123456", "张三", "2022010101", UserRole.STUDENT);
        User lisi = createUser("lisi", "123456", "李四", "2022010102", UserRole.STUDENT);
        User wangwu = createUser("wangwu", "123456", "王五", "2022010103", UserRole.STUDENT);

        currentOf(zhangsan);
        itemService.publish(currentOf(zhangsan), new ItemDtos.CreateRequest(
                ItemType.LOST, "丢失黑色华为蓝牙耳机",
                "黑色华为FreeBuds蓝牙耳机，充电盒背面有一道划痕，耳机柄上贴着蓝色小贴纸",
                ItemCategory.ELECTRONICS, "黑色", "图书馆三楼自习室",
                LocalDateTime.now().minusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0),
                null, "13800000001"));

        currentOf(lisi);
        var headphone = itemService.publish(currentOf(lisi), new ItemDtos.CreateRequest(
                ItemType.FOUND, "拾到黑色无线蓝牙耳机一副",
                "在图书馆三楼自习室靠窗座位捡到黑色无线蓝牙耳机，带充电盒，盒背有划痕",
                ItemCategory.ELECTRONICS, "黑色", "图书馆三楼自习室",
                LocalDateTime.now().minusDays(1).withHour(11).withMinute(30).withSecond(0).withNano(0),
                null, "13800000002"));

        currentOf(zhangsan);
        itemService.publish(currentOf(zhangsan), new ItemDtos.CreateRequest(
                ItemType.LOST, "丢失校园卡一张（姓名张三）",
                "校园卡丢失，卡面姓名张三，学号2022010101，可能落在第二食堂",
                ItemCategory.CARD, "白色", "第二食堂二楼",
                LocalDateTime.now().minusDays(2).withHour(11).withMinute(50).withSecond(0).withNano(0),
                null, "13800000001"));

        currentOf(wangwu);
        var foundCard = itemService.publish(currentOf(wangwu), new ItemDtos.CreateRequest(
                ItemType.FOUND, "第二食堂捡到校园卡",
                "在第二食堂二楼餐桌上捡到一张校园卡，卡面姓名似为张三，已交至失物招领处",
                ItemCategory.CARD, "白色", "第二食堂二楼",
                LocalDateTime.now().minusDays(2).withHour(13).withMinute(10).withSecond(0).withNano(0),
                null, "13800000003"));

        currentOf(lisi);
        itemService.publish(currentOf(lisi), new ItemDtos.CreateRequest(
                ItemType.LOST, "丢失蓝色保温杯",
                "蓝色不锈钢保温杯，杯身有一道白色贴纸，杯盖为黑色",
                ItemCategory.DAILY, "蓝色", "教学楼A201",
                LocalDateTime.now().minusDays(1).withHour(8).withMinute(10).withSecond(0).withNano(0),
                null, "13800000002"));

        currentOf(wangwu);
        itemService.publish(currentOf(wangwu), new ItemDtos.CreateRequest(
                ItemType.FOUND, "教学楼A栋拾到保温杯",
                "教学楼A栋教室捡到一个不锈钢保温杯，颜色偏暗，已放置在A栋值班室",
                ItemCategory.DAILY, "银色", "教学楼A栋",
                LocalDateTime.now().minusDays(1).withHour(18).withMinute(40).withSecond(0).withNano(0),
                null, "13800000003"));

        currentOf(wangwu);
        itemService.publish(currentOf(wangwu), new ItemDtos.CreateRequest(
                ItemType.FOUND, "体育馆门口拾到黑色雨伞",
                "黑色长柄雨伞，伞柄为木质，遗落在体育馆东门台阶",
                ItemCategory.DAILY, "黑色", "体育馆东门",
                LocalDateTime.now().minusDays(2).withHour(20).withMinute(0).withSecond(0).withNano(0),
                null, "13800000003"));

        currentOf(lisi);
        itemService.publish(currentOf(lisi), new ItemDtos.CreateRequest(
                ItemType.LOST, "丢失银色苹果手机",
                "iPhone 13 银色，手机壳为透明硅胶，锁屏壁纸是猫，在操场看台丢失",
                ItemCategory.ELECTRONICS, "银色", "操场看台",
                LocalDateTime.now().minusDays(3).withHour(15).withMinute(0).withSecond(0).withNano(0),
                null, "13800000002"));

        // 两条待审核申请，方便直接体验审核流程
        currentOf(zhangsan);
        orderService.apply(currentOf(zhangsan), new OrderDtos.ApplyRequest(
                foundCard.item().id(), "卡面姓名张三，学号2022010101，可提供学生证核对", null));
        orderService.apply(currentOf(zhangsan), new OrderDtos.ApplyRequest(
                headphone.item().id(), "耳机柄上有我自己贴的蓝色小贴纸", null));

        log.info("演示数据初始化完成：admin/admin123，其余账号密码 123456");
        log.info("已生成 8 条物品信息与 2 条待审核订单");
    }

    private User createUser(String username, String rawPassword, String realName,
                            String studentNo, UserRole role) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(PasswordHasher.hash(rawPassword));
        user.setRealName(realName);
        user.setStudentNo(studentNo);
        user.setRole(role);
        return userRepository.save(user);
    }

    private CurrentUser currentOf(User user) {
        return new CurrentUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
    }
}
