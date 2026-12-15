# Contributing

Run `bash verify.sh` before proposing changes. Include a minimal reproducer for each behavioral fix. Update [src/test/java/dev/ranaut/EngineTest.java](src/test/java/dev/ranaut/EngineTest.java) and describe the effect on memory use and running time.

A single-SKU deterministic model. Concurrent callers must serialize commands in a durable journal first. Time is integer-valued and expiration wins at an exact boundary.
