"""
全局配置：从环境变量读取，便于 docker compose 与日后远程部署同一套镜像。

为什么用 pydantic-settings：类型清晰，默认值和文档集中在一处，初学者改 .env 即可。
"""

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    # 数据库
    database_url: str = "postgresql+asyncpg://zhijia:zhijia@localhost:15432/zhijia"

    # MQTT（API 进程内桥接订阅 state）
    mqtt_host: str = "127.0.0.1"
    mqtt_port: int = 1884
    # 仅告知替身连宿主机端口时用
    host_mqtt_port: int = 1884

    # 邮件（Mailpit）；日志里也会打 OTP
    smtp_host: str = "127.0.0.1"
    smtp_port: int = 18025

    jwt_secret: str = "dev-jwt-secret-change-in-production"
    admin_token: str = "dev-admin-change-me"
    internal_api_secret: str = "dev-internal-secret"

    # 是否允许 App 匿名 MQTT（见 README）
    mqtt_app_anonymous: bool = True

    # 替身容器
    standin_image: str = "smarthome-standin:local"
    docker_network: str = "smarthome-cloud_default"
    # Mosquitto 动态 passwd/ACL 目录（容器内路径；api 容器挂卷时与 broker 共享）
    mosquitto_dynamic_dir: str = "/mosquitto/dynamic"
    # compose 默认项目名 smarthome-cloud → 容器名 smarthome-cloud-mosquitto-1（见 docker-compose.yml）
    mosquitto_container: str = "smarthome-cloud-mosquitto-1"
    # auto=容器内 local、宿主机 docker exec；也可显式 local / docker
    mosquitto_manage_mode: str = "auto"

    # OTP 策略
    otp_length: int = 6
    # -------------------------------------------------------------------------
    # 【仅本机临时联调】固定验证码开关（正式/远程环境务必关闭，见 README）
    # 打开后：每次 send OTP 都发同一串数字（默认 123456），方便 App 与旧假云习惯对齐。
    # 关闭后：恢复 secrets 随机生成，行为与线上一致。
    # 环境变量：OTP_DEV_FIXED_CODE_ENABLED（默认 true，方便本机 docker compose）
    #          OTP_DEV_FIXED_CODE（默认 123456，须为 otp_length 位数字）
    # -------------------------------------------------------------------------
    otp_dev_fixed_code_enabled: bool = True
    otp_dev_fixed_code: str = "123456"
    otp_ttl_seconds: int = 600
    otp_resend_cooldown_seconds: int = 60
    otp_max_attempts: int = 5
    otp_hourly_send_limit: int = 10

    access_token_ttl_seconds: int = 3600
    refresh_token_ttl_seconds: int = 60 * 60 * 24 * 30
    step_up_ttl_seconds: int = 300


settings = Settings()