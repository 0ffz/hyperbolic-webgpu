import host;

struct Plain {
    float x;
};

[HostStruct("bogus")]
struct BadLayout {
    float x;
};

[HostStruct("uniform")]
struct UsesPlain {
    Plain plain;
    bool flag;
    float values[2];
};
