{
  description = "Scree, a plain black Android home screen";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { nixpkgs, ... }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config = {
          allowUnfree = true;
          android_sdk.accept_license = true;
        };
      };
      # Versions must match app/build.gradle.kts (compileSdk) and the AGP default build-tools.
      # The SDK is read-only, so Gradle cannot download a missing part.
      buildTools = "34.0.0";
      android = pkgs.androidenv.composeAndroidPackages {
        platformVersions = [ "35" ];
        buildToolsVersions = [ buildTools ];
        includeEmulator = false;
        includeSystemImages = false;
        includeNDK = false;
      };
      sdk = "${android.androidsdk}/libexec/android-sdk";
    in
    {
      devShells.${system}.default = pkgs.mkShell {
        packages = [
          pkgs.jdk17
          android.androidsdk
          pkgs.ktlint
          pkgs.nixfmt
        ];
        JAVA_HOME = pkgs.jdk17.home;
        ANDROID_HOME = sdk;
        ANDROID_SDK_ROOT = sdk;
        # The aapt2 from Maven is linked for FHS systems and does not start on NixOS (the dev VMs).
        GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdk}/build-tools/${buildTools}/aapt2";
      };

      formatter.${system} = pkgs.nixfmt;
    };
}
