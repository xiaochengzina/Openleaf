# R8 规则。Room / Coil / Compose 都随包附带 consumer rules，这里只补它们覆盖不到的。
# 反射入口目前只有一处：Coil 通过 ImageLoader.Builder 构建，不需要 keep。
# 若后续加入基于反射的解析（例如 EPUB 的 XML 映射），在此追加对应 keep。
-dontwarn org.slf4j.**
