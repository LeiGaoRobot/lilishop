package cn.lili.modules.promotion.serviceimpl;

import cn.lili.modules.order.aftersale.entity.dos.AfterSale;
import cn.lili.modules.order.order.mapper.OrderGiftCardRecordMapper;
import cn.lili.modules.promotion.mapper.GiftCardCashCredentialMapper;
import cn.lili.modules.promotion.service.GiftCardCashService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GiftCardCashRefundTest {

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class TransactionConfig {
    }

    private EmbeddedDatabase db;
    private AnnotationConfigApplicationContext context;
    private JdbcTemplate jdbc;
    private GiftCardCashService service;

    @BeforeEach
    void setUp() throws Exception {
        db = new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2)
                .addScript("classpath:gift-card-refund.sql").build();
        jdbc = new JdbcTemplate(db);
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.addMapper(OrderGiftCardRecordMapper.class);
        configuration.addMapper(GiftCardCashCredentialMapper.class);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(db);
        factory.setConfiguration(configuration);
        SqlSessionTemplate session = new SqlSessionTemplate(factory.getObject());

        context = new AnnotationConfigApplicationContext();
        context.register(TransactionConfig.class);
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(db));
        context.registerBean(GiftCardCashServiceImpl.class, () -> new GiftCardCashServiceImpl(
                null, null, null, session.getMapper(GiftCardCashCredentialMapper.class), null, null,
                session.getMapper(OrderGiftCardRecordMapper.class), null, null));
        context.refresh();
        service = context.getBean(GiftCardCashService.class);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
        if (db != null) {
            db.shutdown();
        }
    }

    @Test
    void partialRefundCreditsOnlyTheRequestedAmount() {
        assertThat(service.refundMemberCardBalance(refund())).isEqualByComparingTo("10.25");
        assertCreditedOnce();
    }

    @Test
    void replayOfSamePartialRefundCreditsOnlyOnce() {
        AfterSale request = refund();
        service.refundMemberCardBalance(request);
        service.refundMemberCardBalance(request);
        assertCreditedOnce();
    }

    @Test
    void ledgerFailureRollsBackBalanceAndRetryCreditsOnce() {
        jdbc.execute("ALTER TABLE li_order_gift_card_record ADD CONSTRAINT reject_credit CHECK (flow_type <> 'INCREASE')");
        assertThatThrownBy(() -> service.refundMemberCardBalance(refund()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(balance()).isEqualByComparingTo("40.00");
        assertThat(creditCount()).isZero();

        jdbc.execute("ALTER TABLE li_order_gift_card_record DROP CONSTRAINT reject_credit");
        service.refundMemberCardBalance(refund());
        assertCreditedOnce();
    }

    private AfterSale refund() {
        AfterSale request = new AfterSale();
        request.setOrderSn("order-1");
        request.setSn("refund-1");
        request.setActualRefundPrice(new BigDecimal("10.25"));
        return request;
    }

    private BigDecimal balance() {
        return jdbc.queryForObject("SELECT balance FROM li_gift_card_cash_credential WHERE id = 'card-1'", BigDecimal.class);
    }

    private int creditCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM li_order_gift_card_record WHERE flow_type = 'INCREASE'", Integer.class);
    }

    private void assertCreditedOnce() {
        assertThat(balance()).isEqualByComparingTo("50.25");
        assertThat(creditCount()).isEqualTo(1);
        jdbc.queryForObject("SELECT * FROM li_order_gift_card_record WHERE flow_type = 'INCREASE'", (rs, row) -> {
            assertThat(rs.getString("credential_id")).isEqualTo("card-1");
            assertThat(rs.getString("order_sn")).isEqualTo("order-1");
            assertThat(rs.getBigDecimal("change_amount")).isEqualByComparingTo("10.25");
            assertThat(rs.getBigDecimal("balance_after")).isEqualByComparingTo("50.25");
            return true;
        });
    }
}
