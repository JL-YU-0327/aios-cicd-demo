# 交付工单演练

Java 17 + Spring Boot、严格模式 TypeScript、PostgreSQL 17。浏览器访问 / 创建工单、推进状态、模拟异常。仅用于隔离演练，页面不含登录控制。新库从空表开始，不导入旧 SQLite 数据。

## 本地 Docker
在本目录的 PowerShell 中运行以下命令。首次启动前设置本地专用密码，已有卷重启沿用原密码。

    $env:DB_PASSWORD = '替换为本机测试密码'
    docker compose up --build

打开 http://127.0.0.1:8080/ 。docker compose down 保留数据卷。Compose 仅用于本地。

## 本机直接运行
准备 Node 24、JDK 17 或 21、Maven 3.9 和独立 PostgreSQL 测试库，账号具有建表权限。在 PowerShell 运行以下命令。

    $env:DB_URL = 'jdbc:postgresql://127.0.0.1:5432/tickets'
    $env:DB_USER = 'tickets'
    $env:DB_PASSWORD = '替换为测试库密码'
    npm.cmd ci
    npm.cmd run build
    mvn.cmd clean verify
    python smoke.py
    java -jar target/tickets.jar

先编译前端再打包。smoke.py 需要 Python 3，建议设置 JAVA_HOME 指向 JDK。脚本用临时回环端口启动两次 JAR，在测试库留下一个已完成工单。请勿对业务库运行。

## Delivery
将本目录内容放在 Git 仓库根目录。登记 aios-cicd-demo，选择 oci，HTTP 8080，健康检查 /health。Dockerfile 先编译 TypeScript，再跑 Java 单测并生成含静态文件的 JAR。构建需访问基础镜像、npm 与 Maven 仓库，无需业务数据库。

48 隔离 TEST、49 PROD 演练需分别准备独立 PostgreSQL 库和角色。应用容器必须能访问数据库，DB_URL 使用对应网络可解析的主机名。分别配置 DB_URL、DB_USER、DB_PASSWORD，账号需能在专属 schema 创建表及运行 Flyway 迁移。沿用平台的 AIOS_ENV，TEAM_NAME 可自定义。凭据不提交 Git。

1. 发布 TEST，创建 P1 工单并推进，刷新确认。点击模拟 500，按 trace_id 查应用日志，确认 /health 正常。
2. 修改 pom.xml 中 tickets 的项目版本，推送跟踪分支。启用自动构建和自动部署 TEST 后，核对 /api/version、历史工单和镜像摘要。
3. 仅在隔离 TEST 设 FAIL_HEALTH=1 模拟 503，观察失败恢复。改回 0 并重新部署。不要将此变量带到 PROD。
4. 验证通过再手动晋级到 49，确认同镜像、独立数据。镜像回滚不会撤销数据库迁移。
