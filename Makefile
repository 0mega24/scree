# scree Makefile. `make` or `make help` lists the targets.

SHELL := bash
.SHELLFLAGS := -euo pipefail -c
.DELETE_ON_ERROR:
.DEFAULT_GOAL := help
.SUFFIXES:
MAKEFLAGS += --warn-undefined-variables --no-builtin-rules --no-print-directory

# Builds run at low priority, so the desktop stays usable. LOWPRIO=0 turns it off.
LOWPRIO ?= 1
ifeq ($(LOWPRIO),1)
$(shell renice -n 19 -p $$PPID >/dev/null 2>&1; ionice -c 3 -p $$PPID >/dev/null 2>&1)
endif
IN_NIX_SHELL ?=
ifeq ($(IN_NIX_SHELL),)
DEV ?= nix develop --no-update-lock-file -c
else
DEV ?=
endif

GRADLE = $(DEV) ./gradlew --console=plain
KOTLIN = '**/*.kt' '**/*.kts'
ID = dev.omega24.scree.dev

# `make <verb> <noun>`, for example `make check format`: a verb runs the target <verb>/<noun>.
NOUNS = format release
NOUN := $(firstword $(filter $(NOUNS),$(MAKECMDGOALS)))
.PHONY: $(NOUNS)
$(NOUNS): ; @:
%/: ; @echo "usage: make $* <noun>; make help lists them"; exit 2

.PHONY: help
help: ## Show this help
	@awk 'BEGIN {FS = ":.*?## "; printf "Usage: make <verb> [<noun>]\n"} \
	  /^##@/ {printf "\n\033[1m%s\033[0m\n", substr($$0, 5)} \
	  /^[a-z\/]+:.*?## / {sub("/", " ", $$1); printf "  \033[36m%-14s\033[0m %s\n", $$1, $$2}' $(MAKEFILE_LIST)

##@ Build
.PHONY: build build/release run clean
ifeq ($(NOUN),)
build: ## Debug APK, installs beside a release build
	$(GRADLE) assembleDebug
else
build: build/$(NOUN)
endif

build/release: ## Release APK, signed if ~/.config/scree/signing.properties exists
	$(GRADLE) assembleRelease

run: build ## Install the debug APK on the phone over adb and start it
	$(DEV) adb install -r app/build/outputs/apk/debug/app-debug.apk
	$(DEV) adb shell am start -n $(ID)/dev.omega24.scree.MainActivity

clean: ## Remove build output
	$(GRADLE) clean
	rm -rf .gradle .kotlin

##@ Quality
.PHONY: quick check check/format lint test fmt fix
quick: check/format ## Checks without a build

ifeq ($(NOUN),)
# One Gradle call: it runs lint, tests and the build in parallel itself.
check: quick ## The merge gate
	$(GRADLE) lintDebug testDebugUnitTest assembleDebug assembleRelease
else
check: check/$(NOUN)
endif

check/format: ## Fail if a Kotlin or Nix file needs formatting
	$(DEV) ktlint $(KOTLIN)
	$(DEV) nixfmt --check flake.nix

lint: ## Android lint, warnings are errors
	$(GRADLE) lintDebug

test: ## Unit tests, no phone needed
	$(GRADLE) testDebugUnitTest

fmt: ## Format Kotlin and Nix files
	$(DEV) ktlint --format $(KOTLIN)
	$(DEV) nixfmt flake.nix

fix: fmt ## Apply every automatic fix
