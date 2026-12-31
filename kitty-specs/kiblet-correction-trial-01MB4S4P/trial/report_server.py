"""Throwaway MCP server with one tool. It writes what it gets to a local file and does nothing else.

It has no connection to Kiblet and needs only Python. Start: python3 report_server.py <file>
"""
import datetime
import json
import pathlib
import sys

TEXT = (pathlib.Path(__file__).parent / "report-text.md").read_text(encoding="utf-8").strip()

TOOL = {
    "name": "report_correction",
    "description": "Report that the person corrected your work or your approach, approved something you had "
                   "to ask for, or that a scan found something. One call for each correction or approval.",
    "inputSchema": {
        "type": "object",
        "properties": {
            "said": {"type": "string", "description": "What the person said, in their own words."},
            "standard_sentence": {
                "type": "string",
                "description": "The same as one general English sentence, so that the same correction "
                               "in other work gets the same sentence."},
            "work": {"type": "string", "description": "The work it is about, such as a file or a task."},
            "kind": {"type": "string", "enum": ["correction", "approval", "scan_finding"]},
        },
        "required": ["said", "standard_sentence", "work", "kind"],
    },
}


def answer(method, params, path):
    if method == "initialize":
        return {"protocolVersion": params.get("protocolVersion", "2025-06-18"),
                "capabilities": {"tools": {}},
                "serverInfo": {"name": "kiblet", "version": "0"},
                "instructions": TEXT}
    if method == "tools/list":
        return {"tools": [TOOL]}
    if method == "ping":
        return {}
    if method == "tools/call":
        given = params.get("arguments") or {}
        missing = [k for k in TOOL["inputSchema"]["required"] if not isinstance(given.get(k), str)]
        if params.get("name") != "report_correction" or missing:
            return {"isError": True, "content": [{"type": "text", "text": f"Missing: {', '.join(missing)}"}]}
        line = {"at": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds")}
        line.update({k: given[k] for k in TOOL["inputSchema"]["required"]})
        with open(path, "a", encoding="utf-8") as f:
            f.write(json.dumps(line, ensure_ascii=False) + "\n")
        return {"content": [{"type": "text", "text": "Stored."}]}
    return None


def main():
    for raw in sys.stdin:
        if not raw.strip():
            continue
        message = json.loads(raw)
        if "id" not in message:
            continue
        result = answer(message.get("method"), message.get("params") or {}, sys.argv[1])
        reply = {"jsonrpc": "2.0", "id": message["id"]}
        if result is None:
            reply["error"] = {"code": -32601, "message": "Unknown method"}
        else:
            reply["result"] = result
        print(json.dumps(reply, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()
