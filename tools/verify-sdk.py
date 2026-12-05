"""Verify the SDK built from the CloudStream Desktop 1.0.0 source release."""
import argparse
import hashlib
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
HOST_SHA256 = "3d2de1541e3063587c65b3e53c948aa391c529c2d750ad4544acb66cfb514e7a"
ABI = "sdk/kotlin/abi/cloudstream-provider-sdk.api"
SDK_JAR = "sdk/repository/com/lagradost/api/cloudstream-provider-sdk-jvm/0.1.0/cloudstream-provider-sdk-jvm-0.1.0.jar"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sdk", type=Path)
    parser.add_argument("--windows-archive", type=Path)
    args = parser.parse_args()
    pins = {}
    for line in (ROOT / "catalog/sdk-sha256sums").read_text().splitlines():
        expected, relative = line.split("  ", maxsplit=1)
        pins[relative] = expected
        if digest(args.sdk / relative) != expected:
            raise SystemExit(f"SDK artifact differs from the Desktop 1.0.0 build: {relative}")
    if (args.sdk / ABI).read_bytes() != (ROOT / "catalog/cloudstream-provider-sdk.api").read_bytes():
        raise SystemExit("SDK ABI differs from the Desktop 1.0.0 snapshot")
    print("Desktop 1.0.0 JVM SDK, Maven metadata, and ABI verified.")
    if args.windows_archive:
        if digest(args.windows_archive) != HOST_SHA256:
            raise SystemExit("The Windows archive differs from the published Desktop 1.0.0 ZIP.")
        with ZipFile(args.windows_archive) as zip_file:
            libraries = [name for name in zip_file.namelist()
                         if name.startswith("CloudStream Desktop/app/library-jvm-") and name.endswith(".jar")]
            if len(libraries) != 1 or hashlib.sha256(zip_file.read(libraries[0])).hexdigest() != pins[SDK_JAR]:
                raise SystemExit("The published Windows host library differs from the pinned SDK.")
        print("Published Windows host library matches the pinned SDK byte for byte.")


if __name__ == "__main__":
    main()
