# Building 3arabi Desktop providers

Use the Gradle wrapper, Temurin JDK 17, Python 3.11 or later, and the JVM SDK built from the published CloudStream Desktop 1.0.0 source. The Gradle lockfiles pin the compile and validation dependencies. No Android SDK is required.

## Build the Desktop SDK

From a checkout of [CloudStream Desktop v1.0.0](https://github.com/snk-016/cloudstream-desktop/tree/v1.0.0), run the following with an empty SDK output directory.

```sh
./gradlew -p tools/provider-sdk -PstageDir="$SDK_STAGE" \
  checkKotlinAbi publishAllPublicationsToStageRepository
```

Set `SDK_STAGE` to an absolute path. From this repository, verify the resulting Maven artifacts and ABI before building the providers.

```sh
python3 tools/verify-sdk.py "$SDK_STAGE"
```

The optional `--windows-archive` argument compares the SDK library with the published Desktop 1.0.0 Windows portable ZIP.

## Build and validate the providers

```sh
builder="$PWD/tools/provider-builder/standalone"
./gradlew -p "$builder" validateProviders \
  -PsdkRepository="$SDK_STAGE/sdk/repository" \
  -Pcatalog="$builder/release-catalog.json" \
  -PstageDir="$builder/build/release-a"
```

Repeat using `release-b` and compare each provider JAR's SHA-256 digest. Use `--offline` on both runs when the Gradle distribution and dependencies have already been cached. Each artifact is produced under the stage's `providers/` directory as `<public-id>.jar`. Copy it to `packages/<public-id>-v1.jar` to compare it with the published release. Then run:

```sh
python3 tools/verify-feed.py --release
```

The release catalog pins the first publication at version 1. Each source module has a distinct public catalog ID, JVM namespace, and displayed provider name. The independent build-only SDK fixture is available via the default builder catalog and stays outside the release. The provider packages use compile-only host dependencies. See the [credit and license notices](NOTICES.md) for details.
