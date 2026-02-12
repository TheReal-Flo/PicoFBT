# Makefile for BDBodyTracking JNI library
# Adjust paths as needed for your system

JAVA_HOME ?= /usr/lib/jvm/default-java
OPENXR_INCLUDE ?= /usr/include
OPENXR_LIB ?= /usr/lib

# Platform detection
UNAME_S := $(shell uname -s)
ifeq ($(UNAME_S),Linux)
    LIB_EXT = .so
    JAVA_PLATFORM = linux
    CFLAGS += -fPIC
endif
ifeq ($(UNAME_S),Darwin)
    LIB_EXT = .dylib
    JAVA_PLATFORM = darwin
    CFLAGS += -fPIC
endif
ifeq ($(OS),Windows_NT)
    LIB_EXT = .dll
    JAVA_PLATFORM = win32
    CFLAGS += -shared
endif

LIB_NAME = lwjgl_bd_body_tracking
TARGET = lib$(LIB_NAME)$(LIB_EXT)

# Compiler flags
CFLAGS += -shared -O2 -Wall
INCLUDES = -I$(JAVA_HOME)/include -I$(JAVA_HOME)/include/$(JAVA_PLATFORM) -I$(OPENXR_INCLUDE)
LIBS = -L$(OPENXR_LIB) -lopenxr_loader

# Source files
SRC = BDBodyTracking.c
OBJ = $(SRC:.c=.o)

.PHONY: all clean

all: $(TARGET)

$(TARGET): $(OBJ)
	$(CC) $(CFLAGS) -o $@ $^ $(LIBS)

$(OBJ): $(SRC)
	$(CC) $(CFLAGS) $(INCLUDES) -c $< -o $@

clean:
	rm -f $(OBJ) $(TARGET)

install: $(TARGET)
	@echo "Copy $(TARGET) to your Java library path or Minecraft mod directory"
	@echo "On Linux: cp $(TARGET) /usr/lib/ or add to LD_LIBRARY_PATH"
	@echo "On Windows: copy $(TARGET) to the same directory as the mod jar"
	@echo "On macOS: cp $(TARGET) /usr/local/lib/ or add to DYLD_LIBRARY_PATH"

