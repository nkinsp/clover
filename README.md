# clover java orm

## GraalVM Native Image

Clover 是 Java 17 类库。使用 GraalVM 25 构建时，JAR 自带内置类型的反射配置。业务实体和 Repository 在业务模块编译时生成配置。

1. 在 Clover 根目录运行 `mvn install`，或将新版 JAR 发布到业务项目使用的 Maven 仓库。
2. 在定义实体、查询类和 Repository 的各个模块中，保留 Clover 普通依赖，并将下面的路径加入 `maven-compiler-plugin` 的 `configuration/annotationProcessorPaths`。保留已有的 Lombok 等处理器。如果还配置了 `annotationProcessors` 白名单，请同时添加 `com.github.nkinsp.clover.nativeimage.CloverProcessor`。

```xml
<path>
    <groupId>com.github.nkinsp</groupId>
    <artifactId>clover</artifactId>
    <version>v0.0.3</version>
</path>
```

3. 重新编译业务模块，检查 `target/classes/META-INF/native-image/com.github.nkinsp/clover/` 下按类名生成的配置，然后执行应用自身的 Native Image 构建。重命名或删除实体后建议先执行 clean。

处理器支持 `@Table`、`@EntitySelectMapper`、`@EntityCascadeMapper`、`EntityQuery`、`JsonType`、转换器、列渲染器、键生成器和 `BaseRepository` 子接口。未标注且仅通过运行时参数传入的普通 DTO 需要由应用另行提供反射配置。Spring 容器的 AOT 处理、数据库驱动和缓存客户端由应用配置。

### 本地验证

使用 GraalVM 25 和 Maven，在项目根目录执行 `./native-smoke.sh`。脚本在 JVM 和原生程序中验证实体属性读写、SQL 生成和 Repository 代理调用，无需数据库。
