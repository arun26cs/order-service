#!/bin/bash

# Build script for Order Service
# Usage: ./scripts/build.sh [OPTIONS]
#   -c, --clean     Clean build (mvn clean)
#   -d, --docker    Build Docker image
#   -t, --test      Run tests before build
#   -h, --help      Show help

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Configuration
PROJECT_NAME="order-service"
DOCKER_IMAGE="orderservice/${PROJECT_NAME}"
VERSION=$(mvn help:evaluate -Dexpression=project.version -q -DforceStdout)

# Default options
CLEAN=false
DOCKER=false
TEST=false

# Function to print colored output
print_status() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Function to show help
show_help() {
    echo "Usage: ./scripts/build.sh [OPTIONS]"
    echo ""
    echo "Options:"
    echo "  -c, --clean     Clean build (mvn clean)"
    echo "  -d, --docker    Build Docker image"
    echo "  -t, --test      Run tests before build"
    echo "  -h, --help      Show this help message"
    echo ""
    echo "Examples:"
    echo "  ./scripts/build.sh                  # Standard build"
    echo "  ./scripts/build.sh -c -t            # Clean build with tests"
    echo "  ./scripts/build.sh -c -t -d         # Full build with Docker image"
}

# Parse command line arguments
while [[ $# -gt 0 ]]; do
    case $1 in
        -c|--clean)
            CLEAN=true
            shift
            ;;
        -d|--docker)
            DOCKER=true
            shift
            ;;
        -t|--test)
            TEST=true
            shift
            ;;
        -h|--help)
            show_help
            exit 0
            ;;
        *)
            print_error "Unknown option: $1"
            show_help
            exit 1
            ;;
    esac
done

# Build steps
print_status "Building ${PROJECT_NAME} v${VERSION}..."

MVN_CMD="mvn"

if [ "$CLEAN" = true ]; then
    MVN_CMD="${MVN_CMD} clean"
    print_status "Clean build enabled"
fi

MVN_CMD="${MVN_CMD} package"

if [ "$TEST" = false ]; then
    MVN_CMD="${MVN_CMD} -DskipTests"
    print_warning "Tests skipped"
fi

print_status "Running: ${MVN_CMD}"
eval ${MVN_CMD}

# Verify JAR was created
JAR_FILE="target/${PROJECT_NAME}.jar"
if [ ! -f "$JAR_FILE" ]; then
    print_error "Build failed: ${JAR_FILE} not found"
    exit 1
fi

print_status "Build successful: ${JAR_FILE}"

# Build Docker image if requested
if [ "$DOCKER" = true ]; then
    print_status "Building Docker image: ${DOCKER_IMAGE}:${VERSION}"
    docker build -t "${DOCKER_IMAGE}:${VERSION}" -t "${DOCKER_IMAGE}:latest" .
    print_status "Docker image built successfully"
fi

print_status "Build complete!"
echo ""
echo "Next steps:"
echo "  - Run locally:  java -jar ${JAR_FILE}"
echo "  - Docker:       docker-compose up -d"
echo "  - Tests:        mvn test"
