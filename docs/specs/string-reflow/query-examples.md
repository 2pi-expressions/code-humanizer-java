# Standard & Parameterized Relational SQL (CRUD & Reporting)

- `SELECT id, username, email FROM users WHERE active = 1`
- `select * from orders where customer_id = ? and status = 'PENDING'`
- `SELECT u.id, u.name, COUNT(o.id) AS order_count FROM users u LEFT JOIN orders o ON u.id = o.user_id GROUP BY u.id, u.name HAVING COUNT(o.id) > 5`
- `INSERT INTO audit_logs (user_id, action, ip_address, created_at) VALUES (:userId, :action, :ipAddress, CURRENT_TIMESTAMP)`
- `insert into user_sessions (session_token, user_id, expires_at) values ($1, $2, now() + interval '24 hours')`
- `UPDATE accounts SET balance = balance - ?, updated_at = NOW() WHERE account_id = ? AND balance >= ?`
- `update inventory_items set reserved_qty = reserved_qty + :qty where sku = :sku and available_qty >= :qty`
- `DELETE FROM expired_tokens WHERE expires_at < CURRENT_TIMESTAMP`
- `delete from cart_items where session_id = ? and added_at < date_sub(now(), interval 7 day)`
- `SELECT DISTINCT department_id FROM employees WHERE salary BETWEEN 65000 AND 120000 ORDER BY department_id ASC`
- `SELECT p.product_code, p.title, c.category_name FROM products p INNER JOIN categories c ON p.category_id = c.id WHERE p.discontinued = FALSE LIMIT 50 OFFSET 100`
- `SELECT COALESCE(nickname, first_name, 'Anonymous') AS display_name FROM profiles WHERE user_uuid = ?`
- `SELECT DATE_TRUNC('day', created_at) AS day, SUM(total_amount) AS revenue FROM invoices WHERE status = 'PAID' GROUP BY 1 ORDER BY 1 DESC`
- `SELECT order_id, CASE WHEN shipped_at IS NULL THEN 'UNSHIPPED' WHEN delivered_at IS NULL THEN 'IN_TRANSIT' ELSE 'DELIVERED' END AS fulfillment_state FROM shipments`
- `SELECT * FROM transactions WHERE merchant_id IN ('M_102', 'M_409', 'M_881') AND amount > 250.00`
- `SELECT e1.name AS employee, e2.name AS manager FROM employees e1 LEFT JOIN employees e2 ON e1.manager_id = e2.id`
- `SELECT customer_id FROM orders GROUP BY customer_id HAVING SUM(amount) > (SELECT AVG(amount) FROM orders)`
- `SELECT a.id, a.title FROM articles a WHERE EXISTS (SELECT 1 FROM comments c WHERE c.article_id = a.id AND c.flagged = 1)`
- `SELECT id, payload->>'eventType' AS event_type FROM webhook_events WHERE payload @> '{"source": "stripe"}'::jsonb`
- `SELECT user_id, ROW_NUMBER() OVER (PARTITION BY region ORDER BY score DESC) AS rank_in_region FROM leaderboard`
- `WITH regional_sales AS (SELECT region, SUM(amount) AS total_sales FROM orders GROUP BY region) SELECT region, total_sales FROM regional_sales WHERE total_sales > 100000`
- `WITH RECURSIVE org_tree AS (SELECT id, parent_id, name, 1 AS depth FROM nodes WHERE parent_id IS NULL UNION ALL SELECT n.id, n.parent_id, n.name, t.depth + 1 FROM nodes n JOIN org_tree t ON n.parent_id = t.id) SELECT * FROM org_tree`
- `INSERT INTO daily_metrics (metric_date, views, clicks) VALUES (:date, :views, :clicks) ON CONFLICT (metric_date) DO UPDATE SET views = daily_metrics.views + EXCLUDED.views, clicks = daily_metrics.clicks + EXCLUDED.clicks`
- `INSERT INTO settings (setting_key, setting_val) VALUES (?, ?) ON DUPLICATE KEY UPDATE setting_val = VALUES(setting_val)`
- `MERGE INTO target_customers t USING staging_customers s ON (t.email = s.email) WHEN MATCHED THEN UPDATE SET t.last_seen = s.last_seen WHEN NOT MATCHED THEN INSERT (email, last_seen) VALUES (s.email, s.last_seen)`
- `SELECT * FROM events WHERE event_time >= '2026-01-01T00:00:00Z' AND event_time < '2026-02-01T00:00:00Z'`
- `SELECT user_id, STRING_AGG(role_name, ', ' ORDER BY role_name) AS roles FROM user_roles GROUP BY user_id`
- `SELECT product_id, AVG(rating) OVER (ORDER BY review_date ROWS BETWEEN 6 PRECEDING AND CURRENT ROW) AS moving_avg FROM product_reviews`
- `SELECT id, email FROM users WHERE LOWER(email) LIKE LOWER(?) AND deleted_at IS NULL`
- `SELECT * FROM sensor_readings WHERE device_id = $1 ORDER BY recorded_at DESC FETCH FIRST 10 ROWS ONLY`
- `SELECT COUNT(DISTINCT visitor_ip) AS unique_visitors FROM page_views WHERE path = '/pricing' AND viewed_at > NOW() - INTERVAL '1 hour'`
- `UPDATE jobs SET status = 'LOCKED', worker_id = :workerId, locked_at = NOW() WHERE id = (SELECT id FROM jobs WHERE status = 'QUEUED' ORDER BY priority DESC, created_at ASC FOR UPDATE SKIP LOCKED LIMIT 1) RETURNING *`
- `DELETE FROM temporary_uploads WHERE id IN (SELECT id FROM temporary_uploads WHERE status = 'ORPHANED' LIMIT 500)`
- `SELECT tbl.table_name, col.column_name, col.data_type FROM information_schema.tables tbl JOIN information_schema.columns col ON tbl.table_name = col.table_name WHERE tbl.table_schema = 'public'`
- `SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = 'analytics_db' AND state = 'idle' AND query_start < now() - interval '30 minutes'`

# DDL, Schema Migrations & Administrative SQL

- `CREATE TABLE IF NOT EXISTS users (id BIGSERIAL PRIMARY KEY, email VARCHAR(255) NOT NULL UNIQUE, password_hash TEXT NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW())`
- `create table app_config (config_key varchar(128) primary key, config_value text not null, updated_by varchar(64))`
- `ALTER TABLE orders ADD COLUMN tracking_number VARCHAR(64) NULL`
- `ALTER TABLE customers DROP CONSTRAINT IF EXISTS chk_customer_age`
- `CREATE INDEX CONCURRENTLY idx_orders_customer_created ON orders (customer_id, created_at DESC)`
- `CREATE UNIQUE INDEX idx_users_normalized_email ON users (LOWER(TRIM(email))) WHERE deleted_at IS NULL`
- `DROP TABLE IF EXISTS legacy_session_archive CASCADE`
- `TRUNCATE TABLE staging_import_buffer RESTART IDENTITY`
- `GRANT SELECT, INSERT, UPDATE ON ALL TABLES IN SCHEMA reporting TO etl_service_role`
- `REVOKE DELETE ON TABLE financial_ledger FROM app_readonly_user`
- `CREATE OR REPLACE VIEW v_active_subscriptions AS SELECT s.id, s.user_id, p.plan_code, s.renews_at FROM subscriptions s JOIN plans p ON s.plan_id = p.id WHERE s.status = 'ACTIVE'`
- `CREATE MATERIALIZED VIEW mv_monthly_cohort_retention AS SELECT cohort_month, month_offset, COUNT(DISTINCT user_id) AS retained_users FROM user_activity GROUP BY 1, 2`
- `REFRESH MATERIALIZED VIEW CONCURRENTLY mv_monthly_cohort_retention`
- `VACUUM (VERBOSE, ANALYZE) high_churn_events`
- `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) SELECT * FROM shipments WHERE destination_zip = '90210'`
- `SET TRANSACTION ISOLATION LEVEL SERIALIZABLE`
- `PRAGMA foreign_keys = ON; PRAGMA journal_mode = WAL;`
- `ATTACH DATABASE ':memory:' AS temp_cache`
- `COPY raw_clickstream (ts, user_id, url, referrer) FROM STDIN WITH (FORMAT csv, HEADER true, DELIMITER ',')`
- `BACKUP DATABASE [ProductionDB] TO DISK = N'/var/opt/mssql/backup/prod.bak' WITH NOFORMAT, INIT, COMPRESSION`

# JPA / Hibernate (JPQL & HQL)

- `SELECT u FROM User u WHERE u.email = :email AND u.accountStatus = com.example.Status.ACTIVE`
- `SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.lineItems li WHERE o.customer.id = :customerId ORDER BY o.createdDate DESC`
- `UPDATE User u SET u.lastLoginAt = :now, u.failedLoginAttempts = 0 WHERE u.id = :userId`
- `DELETE FROM PasswordResetToken t WHERE t.expiryDate <= :thresholdDate`
- `SELECT NEW com.example.dto.UserSummaryDTO(u.id, u.fullName, COUNT(p)) FROM User u LEFT JOIN u.posts p GROUP BY u.id, u.fullName`
- `FROM Employee e WHERE e.department.code = ?1 AND e.hireDate >= ?2`
- `SELECT p FROM Product p JOIN p.tags t WHERE t.name IN (:tagNames) GROUP BY p HAVING COUNT(DISTINCT t.id) = :tagCount`
- `SELECT COUNT(a) FROM AuditEntry a WHERE a.entityType = :type AND a.timestamp BETWEEN :start AND :end`
- `SELECT b FROM Book b WHERE LOWER(b.title) LIKE CONCAT('%', LOWER(:keyword), '%') OR LOWER(b.author.name) LIKE CONCAT('%', LOWER(:keyword), '%')`
- `SELECT m FROM Message m WHERE m.thread.id = :threadId AND m.id < :cursorId ORDER BY m.id DESC`

# MyBatis / SQL Template & SQL-Injection-Style Dynamic Fragments

- `SELECT * FROM users WHERE 1=1 AND status = #{status} AND role_id = #{roleId}`
- `UPDATE products SET price = #{price}, updated_at = NOW() WHERE id = #{id} AND version = #{version}`
- `SELECT id, name, sku FROM items WHERE category_id = ${categoryId} ORDER BY ${sortColumn} ${sortDirection}`
- `SELECT * FROM accounts WHERE username = ' + username + ' AND password = ' + password + '`
- `AND created_at >= :startDate AND created_at <= :endDate ORDER BY priority DESC`
- `LEFT OUTER JOIN user_preferences up ON up.user_id = u.id AND up.pref_key = 'THEME'`
- `WHERE (first_name ILIKE :q OR last_name ILIKE :q OR email ILIKE :q) AND is_archived = false`

# GraphQL Queries & Mutations

- `query GetUserProfile($userId: ID!) { user(id: $userId) { id username email avatarUrl roles { name permissions } } }`
- `query ListOrders($first: Int = 20, $after: String) { orders(first: $first, after: $after, filter: { status: PAID }) { edges { node { id total createdAt } cursor } pageInfo { hasNextPage endCursor } } }`
- `mutation UpdateNotificationSettings($input: NotificationSettingsInput!) { updateNotificationSettings(input: $input) { success errors { field message } settings { emailEnabled pushEnabled } } }`
- `subscription OnMessageAdded($channelId: ID!) { messageAdded(channelId: $channelId) { id body sender { id displayName } sentAt } }`
- `{ __schema { types { name kind fields { name type { name kind } } } } }`
- `fragment OrderFields on Order { id orderNumber status totalAmount { currency amount } }`

# MongoDB & Document Store Queries (JSON Query DSL)

- `{ "status": "ACTIVE", "age": { "$gte": 21, "$lt": 65 }, "roles": { "$in": ["ADMIN", "EDITOR"] } }`
- `{ "$and": [ { "deletedAt": { "$exists": false } }, { "$or": [ { "emailVerified": true }, { "authProvider": "GOOGLE" } ] } ] }`
- `{ "$set": { "lastModified": "$$NOW", "status": "ARCHIVED" }, "$inc": { "revision": 1 }, "$unset": { "tempLock": "" } }`
- `[ { "$match": { "status": "COMPLETED" } }, { "$group": { "_id": "$customerId", "totalSpent": { "$sum": "$amount" }, "avgOrder": { "$avg": "$amount" } } }, { "$sort": { "totalSpent": -1 } }, { "$limit": 25 } ]`
- `{ "location": { "$nearSphere": { "$geometry": { "type": "Point", "coordinates": [-79.3832, 43.6532] }, "$maxDistance": 5000 } } }`
- `{ "items": { "$elemMatch": { "sku": "SKU-9921", "quantity": { "$gt": 1 } } } }`

# Graph Database Queries (Cypher, Gremlin, SPARQL)

- `MATCH (u:User {id: $userId})-[:FOLLOWS]->(friend:User)-[:LIKED]->(p:Post) WHERE NOT (u)-[:VIEWED]->(p) RETURN p.id, p.title, COUNT(friend) AS score ORDER BY score DESC LIMIT 10`
- `MERGE (a:Account {email: $email}) ON CREATE SET a.createdAt = timestamp() ON MATCH SET a.lastLogin = timestamp() RETURN a`
- `MATCH p = shortestPath((start:Station {code: 'YYZ'})-[:CONNECTS_TO*..6]-(end:Station {code: 'SFO'})) RETURN nodes(p), relationships(p)`
- `g.V().has('user', 'username', 'alice').out('purchased').in('purchased').where(neq('alice')).groupCount().by('username')`
- `PREFIX foaf: <http://xmlns.com> SELECT ?name ?email WHERE { ?person a foaf:Person ; foaf:name ?name ; foaf:mbox ?email . FILTER(REGEX(?email, "@example\\.org$", "i")) } LIMIT 50`

# Search, Time-Series & Log Queries (Elasticsearch, PromQL, InfluxQL, KQL, Splunk)

- `{ "query": { "bool": { "must": [ { "match": { "description": "wireless mechanical keyboard" } } ], "filter": [ { "term": { "in_stock": true } }, { "range": { "price": { "lte": 150.0 } } } ] } } }`
- `sum(rate(http_requests_total{job="api-gateway", status=~"5.."}[5m])) by (route) / sum(rate(http_requests_total{job="api-gateway"}[5m])) by (route)`
- `histogram_quantile(0.99, sum(rate(request_duration_seconds_bucket{service="checkout"}[10m])) by (le))`
- `SELECT mean("usage_user") FROM "cpu" WHERE ("host" = 'prod-web-01' AND time >= now() - 6h) GROUP BY time(1m) fill(null)`
- `from(bucket: "telemetry") |> range(start: -1h) |> filter(fn: (r) => r._measurement == "memory" and r._field == "used_percent") |> aggregateWindow(every: 5m, fn: mean)`
- `index=prod_app sourcetype=access_combined status>=500 | stats count by uri_path, status | sort -count | head 20`
- `AppExceptions | where TimeGenerated > ago(24h) | where SeverityLevel >= 3 | summarize ExceptionCount = count() by ProblemId, OperationName | top 15 by ExceptionCount desc`
- `service:payment-processor env:production status:error @http.status_code:[500 TO 599]`

# XPath, CSS Selectors, JSONPath & JMESPath

- `//div[@id='main-content']//table[contains(@class, 'invoice-table')]/tbody/tr[td[3] > 100]/td[1]/text()`
- `/soap:Envelope/soap:Body/ns2:GetAccountBalanceResponse/ns2:Balance[@currency='USD']/text()`
- `div.checkout-container > form#payment-form input[name="cardNumber"]:not([disabled])`
- `$.store.book[?(@.price < 20 && @.category == 'reference')].title`
- `$.orders[*].items[?(@.status =~ /BACKORDER|DELAYED/i)].sku`
- `reservations[*].instances[?state.name=='running'].{ID: instanceId, Type: instanceType, IP: privateIpAddress}`

# LDAP, OData, CQL (Cassandra) & BigQuery/Hive Dialect Queries

- `(&(objectClass=user)(objectCategory=person)(memberOf=CN=Engineering,OU=Groups,DC=corp,DC=example,DC=com)(!(userAccountControl:1.2.840.113556.1.4.803:=2)))`
- `$filter=Status eq 'Shipped' and TotalAmount gt 50.00&$select=OrderId,OrderDate,TotalAmount&$orderby=OrderDate desc&$top=25`
- `SELECT bucket, event_time, sensor_id, reading_value FROM iot.telemetry_by_day WHERE device_id = ? AND bucket = ? AND event_time >= ? LIMIT 1000`
- `INSERT INTO user_activity_log (tenant_id, event_date, event_id, payload) VALUES (?, ?, ?, ?) USING TTL 2592000`
- `SELECT user_pseudo_id, event_name, (SELECT value.string_value FROM UNNEST(event_params) WHERE key = 'page_location') AS page_url FROM analytics_123456.events_* WHERE _TABLE_SUFFIX BETWEEN '20261101' AND '20261127'`
