[
    {
        "name": "cta",
        "vendor": "customendpoint",
        "apiKey": "${input:chat.lm.secret.18669bd7}", freellmapi-ef24c5e3dfaec8be076cc59027ea1165423e0449d27eb322
        "apiType": "chat-completions",
        "models": [
            {
                "id": "auto",
                "name": "FreeLLMAPI Auto",
                "url": "http://127.0.0.1:31415/v1/chat/completions",
                "toolCalling": true,
                "vision": false,
                "maxInputTokens": 90000,
                "maxOutputTokens": 8000
            }
        ]
    }
].\llama-server.exe -m ".\Qwen4-35B-A3B-UD-IQ4_XS-00001-of-00002.gguf" `
  -ngl 99 -fa on -c 65536 `
  --load-mode mmap --lazy-mode on `
  -ot per_layer_token_embd=CPU `
  --spec-type draft-mtp --spec-draft-n-max 2 `
  --jinja --port 8080