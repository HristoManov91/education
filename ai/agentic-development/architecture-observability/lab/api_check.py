"""Run real oasdiff; a tool/parse failure is not a successful negative control."""
import subprocess

def check(name, expected):
    result = subprocess.run(["oasdiff", "breaking", "fixtures/api-base.json",
                             f"fixtures/api-{name}.json", "--fail-on", "ERR", "--format", "text"],
                            text=True, capture_output=True)
    print(result.stdout, result.stderr)
    if expected is None:
        assert result.returncode == 0, (name, result.returncode)
    else:
        assert result.returncode == 1, (name, result.returncode)
        assert all(word in result.stdout.lower() for word in expected), (name, result.stdout)

if __name__ == "__main__":
    check("compatible", None)
    check("removed", ["post", "/orders"])
    check("required", ["note", "required"])
