from fastapi import FastAPI

app = FastAPI(title="DropI")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
