package com.campus.lostfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campus.lostfound.common.BizException;
import com.campus.lostfound.config.CurrentUser;
import com.campus.lostfound.config.PasswordHasher;
import com.campus.lostfound.domain.entity.ClaimOrder;
import com.campus.lostfound.domain.entity.Item;
import com.campus.lostfound.domain.entity.User;
import com.campus.lostfound.domain.enums.ItemCategory;
import com.campus.lostfound.domain.enums.ItemStatus;
import com.campus.lostfound.domain.enums.ItemType;
import com.campus.lostfound.domain.enums.OrderStatus;
import com.campus.lostfound.domain.enums.UserRole;
import com.campus.lostfound.dto.ItemDtos;
import com.campus.lostfound.dto.OrderDtos;
import com.campus.lostfound.repository.ClaimOrderRepository;
import com.campus.lostfound.repository.ItemRepository;
import com.campus.lostfound.repository.UserRepository;
import com.campus.lostfound.service.ItemService;
import com.campus.lostfound.service.MatchService;
import com.campus.lostfound.service.OrderService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 认领流程集成测试：覆盖发布、匹配、申请、审核、完成、取消与各类异常分支。
 */
@SpringBootTest
class ClaimFlowIntegrationTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ItemRepository itemRepository;
    @Autowired
    private ClaimOrderRepository orderRepository;
    @Autowired
    private ItemService itemService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private MatchService matchService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /* ---------------- 用例 ---------------- */

    @Test
    @DisplayName("发布招领信息后应自动匹配到同物品的失物")
    void publishShouldTriggerMatching() {
        User loser = newUser("loser");
        User finder = newUser("finder");

        Item lost = publish(loser, ItemType.LOST, "丢失黑色华为蓝牙耳机",
                "黑色华为FreeBuds，充电盒背面有划痕", ItemCategory.ELECTRONICS,
                "黑色", "图书馆三楼自习室", LocalDateTime.now().minusHours(5));
        Item found = publish(finder, ItemType.FOUND, "拾到黑色无线蓝牙耳机",
                "图书馆三楼捡到黑色蓝牙耳机，带充电盒", ItemCategory.ELECTRONICS,
                "黑色", "图书馆三楼自习室", LocalDateTime.now().minusHours(2));

        var matches = matchService.listByItem(lost.getId(), ItemType.LOST);
        assertThat(matches).isNotEmpty();
        assertThat(matches.get(0).score()).isGreaterThan(0.55);
        assertThat(matches.get(0).found().id()).isEqualTo(found.getId());
    }

    @Test
    @DisplayName("申请 → 审核通过 → 确认归还，订单与物品状态应正确流转")
    void fullClaimFlow() {
        User finder = newUser("flow_finder");
        User owner = newUser("flow_owner");
        Item foundItem = publish(finder, ItemType.FOUND, "拾到校园卡一张",
                "第二食堂捡到校园卡，姓名张三", ItemCategory.CARD,
                "白色", "第二食堂", LocalDateTime.now().minusHours(3));

        var order = orderService.apply(currentOf(owner),
                new OrderDtos.ApplyRequest(foundItem.getId(), "卡面姓名张三，学号2022010101", null));
        assertThat(order.status()).isEqualTo(OrderStatus.PENDING.name());

        var approved = orderService.audit(currentOf(finder), order.id(),
                new OrderDtos.AuditRequest(true, "信息核对无误"));
        assertThat(approved.status()).isEqualTo(OrderStatus.APPROVED.name());
        assertThat(itemRepository.findById(foundItem.getId()).orElseThrow().getStatus())
                .isEqualTo(ItemStatus.CLAIMED);

        var completed = orderService.complete(currentOf(finder), order.id());
        assertThat(completed.status()).isEqualTo(OrderStatus.COMPLETED.name());
        assertThat(itemRepository.findById(foundItem.getId()).orElseThrow().getStatus())
                .isEqualTo(ItemStatus.CLOSED);
    }

    @Test
    @DisplayName("不能认领自己发布的信息")
    void cannotClaimOwnItem() {
        User finder = newUser("self_finder");
        Item item = publish(finder, ItemType.FOUND, "拾到水杯", "蓝色保温杯",
                ItemCategory.DAILY, "蓝色", "教学楼", LocalDateTime.now().minusHours(1));

        assertThatThrownBy(() -> orderService.apply(currentOf(finder),
                new OrderDtos.ApplyRequest(item.getId(), "我的", null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("自己发布");
    }

    @Test
    @DisplayName("同一用户重复申请应被拦截")
    void duplicateApplyShouldBeRejected() {
        User finder = newUser("dup_finder");
        User owner = newUser("dup_owner");
        Item item = publish(finder, ItemType.FOUND, "拾到钥匙串", "三把钥匙带蓝色扣",
                ItemCategory.KEY, "蓝色", "南门", LocalDateTime.now().minusHours(2));

        orderService.apply(currentOf(owner), new OrderDtos.ApplyRequest(item.getId(), "蓝色钥匙扣", null));

        assertThatThrownBy(() -> orderService.apply(currentOf(owner),
                new OrderDtos.ApplyRequest(item.getId(), "再申请一次", null)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("重复");
    }

    @Test
    @DisplayName("一个申请通过后，同物品其他待审核申请应自动驳回")
    void approveShouldRejectCompetingOrders() {
        User finder = newUser("race_finder");
        User applicantA = newUser("race_a");
        User applicantB = newUser("race_b");
        Item item = publish(finder, ItemType.FOUND, "拾到黑色雨伞", "长柄雨伞，木质伞柄",
                ItemCategory.DAILY, "黑色", "体育馆东门", LocalDateTime.now().minusHours(4));

        var orderA = orderService.apply(currentOf(applicantA),
                new OrderDtos.ApplyRequest(item.getId(), "我的伞，伞柄有刻字", null));
        var orderB = orderService.apply(currentOf(applicantB),
                new OrderDtos.ApplyRequest(item.getId(), "我的伞，黑色长柄", null));

        orderService.audit(currentOf(finder), orderA.id(), new OrderDtos.AuditRequest(true, "核对通过"));

        ClaimOrder competing = orderRepository.findById(orderB.id()).orElseThrow();
        assertThat(competing.getStatus()).isEqualTo(OrderStatus.REJECTED);
        assertThat(competing.getAuditRemark()).contains("自动失效");
    }

    @Test
    @DisplayName("物品已被认领后，后续审核应失败")
    void auditAfterClaimedShouldFail() {
        User finder = newUser("conflict_finder");
        User a = newUser("conflict_a");
        User b = newUser("conflict_b");
        Item item = publish(finder, ItemType.FOUND, "拾到充电宝", "白色小米充电宝",
                ItemCategory.ELECTRONICS, "白色", "实验楼", LocalDateTime.now().minusHours(1));

        var orderA = orderService.apply(currentOf(a), new OrderDtos.ApplyRequest(item.getId(), "A", null));
        var orderB = orderService.apply(currentOf(b), new OrderDtos.ApplyRequest(item.getId(), "B", null));
        orderService.audit(currentOf(finder), orderA.id(), new OrderDtos.AuditRequest(true, "ok"));

        // B 的订单已被自动驳回，再次审核应触发状态机拦截
        assertThatThrownBy(() -> orderService.audit(currentOf(finder), orderB.id(),
                new OrderDtos.AuditRequest(true, "再通过一次")))
                .isInstanceOf(BizException.class);
    }

    @Test
    @DisplayName("取消已通过的订单后，物品应回到待认领状态")
    void cancelApprovedOrderShouldReleaseItem() {
        User finder = newUser("cancel_finder");
        User applicant = newUser("cancel_applicant");
        Item item = publish(finder, ItemType.FOUND, "拾到笔记本", "黑色笔记本",
                ItemCategory.BOOK, "黑色", "教学楼A栋", LocalDateTime.now().minusHours(2));

        var order = orderService.apply(currentOf(applicant),
                new OrderDtos.ApplyRequest(item.getId(), "我的笔记本", null));
        orderService.audit(currentOf(finder), order.id(), new OrderDtos.AuditRequest(true, "ok"));
        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus())
                .isEqualTo(ItemStatus.CLAIMED);

        orderService.cancel(currentOf(applicant), order.id());
        assertThat(itemRepository.findById(item.getId()).orElseThrow().getStatus())
                .isEqualTo(ItemStatus.PUBLISHED);
    }

    @Test
    @DisplayName("超时未审核的订单应被系统置为失效")
    void staleOrderShouldExpire() {
        User finder = newUser("expire_finder");
        User applicant = newUser("expire_applicant");
        Item item = publish(finder, ItemType.FOUND, "拾到手机", "银色苹果手机",
                ItemCategory.ELECTRONICS, "银色", "操场", LocalDateTime.now().minusHours(1));
        var order = orderService.apply(currentOf(applicant),
                new OrderDtos.ApplyRequest(item.getId(), "我的手机", null));

        // createdAt 是 updatable=false，这里直接用 SQL 回填时间模拟长期未处理
        jdbcTemplate.update("update t_claim_order set created_at = ? where id = ?",
                LocalDateTime.now().minusDays(10), order.id());

        int expired = orderService.expireStaleOrders(3);
        assertThat(expired).isGreaterThanOrEqualTo(1);
        assertThat(orderRepository.findById(order.id()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.EXPIRED);
    }

    /* ---------------- 测试数据构造 ---------------- */

    private User newUser(String prefix) {
        User user = new User();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        user.setUsername(prefix + "_" + suffix);
        user.setPasswordHash(PasswordHasher.hash("123456"));
        user.setRealName("测试用户" + suffix);
        user.setStudentNo("S" + suffix);
        user.setRole(UserRole.STUDENT);
        return userRepository.save(user);
    }

    private Item publish(User publisher, ItemType type, String title, String desc,
                         ItemCategory category, String color, String location, LocalDateTime eventTime) {
        var request = new ItemDtos.CreateRequest(type, title, desc, category, color, location,
                eventTime, null, "13800000000");
        var result = itemService.publish(currentOf(publisher), request);
        return itemRepository.findById(result.item().id()).orElseThrow();
    }

    private CurrentUser currentOf(User user) {
        return new CurrentUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
    }
}
