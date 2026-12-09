# Regular Expressions (Validation, Parsing, Lookarounds & Escapes)

- `^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$`
- `^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{12,}$`
- `^\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])T([01]\d|2[0-3]):[0-5]\d:[0-5]\d(\.\d+)?(Z|[+-][01]\d:[0-5]\d)$`
- `^(?:(?:25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(?:25[0-5]|2[0-4]\d|[01]?\d\d?)$`
- `^https?:\/\/(?:www\.)?[-a-zA-Z0-9@:%._\+~#=]{1,256}\.[a-zA-Z0-9()]{1,6}\b(?:[-a-zA-Z0-9()@:%_\+.~#?&\/=]*)$`
- `(?<=\buser_id=)[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}`
- `^([A-Z]{2,5})-(\d{4,8})(?:-([A-Z0-9]{1,4}))?$`
- `(?i)\b(select|insert|update|delete|drop|union|exec)\b\s+.*?\b(from|into|set|table|where)\b`
- `^(\+?1[-.\s]?)?\(?([2-9][0-8][0-9])\)?[-.\s]?([2-9][0-9]{2})[-.\s]?([0-9]{4})$`
- `(?m)^\s*([a-zA-Z_][a-zA-Z0-9_.-]*)\s*=\s*(?:"([^"\\]*(?:\\.[^"\\]*)*)"|'([^']*)'|([^\s#]+))\s*(?:#.*)?$`
- `\/\*[\s\S]*?\*\/|\/\/[^\r\n]*`
- `^(?!.*\.\.)(?!.*\.$)[^\W][\w.]{2,29}$`
- `\$\{([a-zA-Z_][a-zA-Z0-9_]*)(?::-(.*?))?\}`
- `^arn:aws:[a-z0-9-]+:[a-z0-9-]*:\d{12}:[a-zA-Z0-9-_\/:.]+$`
- `^(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13})$`

# HTML, SVG & Templating Snippets (UI Fragments, Emails, XSS/Sanitizer Fixtures)

- `<div class="alert alert-warning" role="alert"><strong>Warning:</strong> Your session will expire in 5 minutes.</div>`
- `<form action="/api/v1/login" method="POST"><input type="hidden" name="_csrf" value="{{csrfToken}}"><button type="submit">Sign In</button></form>`
- `<a href="https://example.com" target="_blank" rel="noopener noreferrer">Reset Password</a>`
- `<table class="data-grid"><thead><tr><th>ID</th><th>Status</th><th>Amount</th></tr></thead><tbody><tr><td>1042</td><td>PAID</td><td>$49.99</td></tr></tbody></table>`
- `<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0">`
- `<script type="application/ld+json">{"@context":"https://schema.org","@type":"Organization","name":"Acme Corp"}</script>`
- `<svg xmlns="http://w3.org" viewBox="0 0 24 24" fill="none" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"/></svg>`
- `<img src="data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAUA" alt="Status indicator" width="16" height="16"/>`
- `<ul>{{#each items}}<li data-id="{{this.id}}">{{this.label}} - ${{this.price}}</li>{{/each}}</ul>`
- `<span style="color: #d9534f; font-weight: 600;">Error: Invalid verification code.</span>`

# XML, SOAP, Maven/Spring Config & SAML Fragments

- `<?xml version="1.0" encoding="UTF-8"?><note><to>Alice</to><from>Bob</from><heading>Reminder</heading><body>Deploy build #42</body></note>`
- `<soapenv:Envelope xmlns:soapenv="http://xmlsoap.org" xmlns:ser="http://example.com"><soapenv:Header/><soapenv:Body><ser:GetOrderStatus><orderId>98765</orderId></ser:GetOrderStatus></soapenv:Body></soapenv:Envelope>`
- `<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId><version>3.4.1</version></dependency>`
- `<bean id="dataSource" class="com.zaxxer.hikari.HikariDataSource" destroy-method="close"><property name="jdbcUrl" value="jdbc:postgresql://localhost:5432/app"/></bean>`
- `<saml2:Attribute Name="urn:oid:0.9.2342.19200300.100.1.3" NameFormat="urn:oasis:names:tc:SAML:2.0:attrname-format:uri"><saml2:AttributeValue>user@example.com</saml2:AttributeValue></saml2:Attribute>`
- `<logger name="org.hibernate.SQL" level="DEBUG" additivity="false"><appender-ref ref="CONSOLE"/></logger>`
- `<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Transitional//EN" "http://w3.org">`
- `<Error><Code>NoSuchKey</Code><Message>The specified key does not exist.</Message><Key>exports/2026/report.csv</Key></Error>`

# JSON, NDJSON & Structured Config Payloads (API Bodies, Schemas, JWT Claims)

- `{"event":"user.created","timestamp":"2026-11-27T13:00:00Z","data":{"id":"usr_8912","email":"jane@example.com","roles":["ADMIN","USER"]}}`
- `{"error":{"code":"RATE_LIMIT_EXCEEDED","message":"Too many requests","retryAfterSeconds":60}}`
- `{"$schema":"https://json-schema.org","type":"object","required":["id","amount"],"properties":{"id":{"type":"string"},"amount":{"type":"number","minimum":0}}}`
- `{"sub":"1234567890","iss":"https://example.com","aud":"api-gateway","iat":1732712400,"exp":1732716000,"scope":"read:orders write:orders"}`
- `{"version":"2.0.0","tasks":[{"label":"build","type":"shell","command":"./gradlew assemble","group":{"kind":"build","isDefault":true}}]}`
- `{"query":"mutation($id:ID!){deleteItem(id:$id){deletedId}}","variables":{"id":"item_551"}}`
- `{"mappings":{"properties":{"created_at":{"type":"date"},"status":{"type":"keyword"},"embedding":{"type":"dense_vector","dims":768}}}}`
- `[{"op":"replace","path":"/user/email","value":"new.address@example.com"},{"op":"remove","path":"/user/tempFlag"}]`
- `{"service":{"name":"checkout-worker","replicas":3,"env":{"LOG_LEVEL":"INFO","FEATURE_NEW_FLOW":"true"}}}`
- `{"status":"UP","components":{"db":{"status":"UP","details":{"database":"PostgreSQL","validationQuery":"isValid()"}},"redis":{"status":"UP"}}}`

# Cron Expressions, Quartz Schedules & Rate/Interval DSLs

- `0 0/15 * * * ?`
- `0 30 2 * * MON-FRI`
- `*/5 * * * * /usr/local/bin/healthcheck.sh >> /var/log/cron.log 2>&1`
- `0 0 1 1,4,7,10 *`
- `0 15 10 ? * 6L`
- `0 0/30 8-17 ? * MON-FRI *`
- `0 45 23 L * ?`
- `cron(0 12 * * ? *)`
- `rate(15 minutes)`
- `@reboot /opt/agent/bin/bootstrap --daemon`
- `RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE,FR;COUNT=12`
- `P1Y2M3DT4H5M6S`
