CREATE TABLE li_gift_card_cash_credential (
    id VARCHAR PRIMARY KEY, create_by VARCHAR, create_time TIMESTAMP, update_by VARCHAR,
    update_time TIMESTAMP, delete_flag BOOLEAN DEFAULT FALSE, activity_id VARCHAR,
    create_batch_id VARCHAR, issue_batch_id VARCHAR, card_no VARCHAR, card_secret VARCHAR,
    card_type VARCHAR, pickup_trade_sn VARCHAR, face_value DECIMAL(12,2), member_id VARCHAR,
    bind_time TIMESTAMP, activate_member_id VARCHAR, activate_time TIMESTAMP, expire_time TIMESTAMP,
    balance DECIMAL(12,2), status VARCHAR
);

CREATE TABLE li_order_gift_card_record (
    id VARCHAR PRIMARY KEY, create_by VARCHAR, create_time TIMESTAMP, update_by VARCHAR,
    update_time TIMESTAMP, delete_flag BOOLEAN DEFAULT FALSE DEFAULT ON NULL, order_sn VARCHAR,
    trade_sn VARCHAR, member_id VARCHAR, credential_id VARCHAR, card_no VARCHAR,
    deduct_amount DECIMAL(12,2), change_amount DECIMAL(12,2), balance_after DECIMAL(12,2),
    flow_type VARCHAR, biz_type VARCHAR, biz_sn VARCHAR
);

INSERT INTO li_gift_card_cash_credential (id, face_value, balance, activate_member_id)
VALUES ('card-1', 100.00, 40.00, 'member-1');
INSERT INTO li_order_gift_card_record (id, order_sn, credential_id, deduct_amount, flow_type)
VALUES ('debit-1', 'order-1', 'card-1', 60.00, 'DECREASE');
