 import React, { useEffect, useRef, useState } from 'react';
import JSEncrypt from "jsencrypt";

function Bubble({ who, text }) {
  return <div className={`bubble ${who === 'user' ? 'user' : 'bot'}`}>{text}</div>;
}

export default function App() {
  const [pubKey, setPubKey] = useState(null);
  const [input, setInput] = useState('');
  const [chat, setChat] = useState([
    { who: 'bot', text: 'Hello — ask me to book, cancel, check PNR, fares, apply code...' }
  ]);
  const chatRef = useRef();

  useEffect(() => {
    fetch('http://localhost:8080/chatbot/publicKey')
      .then(r => r.text())
      .then(k => setPubKey(k))
      .catch(() =>
        setChat(c => [...c, { who: 'bot', text: 'Could not fetch public key from server.' }])
      );
  }, []);

  useEffect(() => {
    if (chatRef.current) chatRef.current.scrollTop = chatRef.current.scrollHeight;
  }, [chat]);

  async function send() {
    if (!input.trim()) return;
    setChat(c => [...c, { who: 'user', text: input }]);
    const payload = JSON.stringify({ text: input });
    if (!pubKey) {
      setChat(c => [...c, { who: 'bot', text: 'Public key not loaded.' }]);
      return;
    }

    try {
      const encryptor = new JSEncrypt();
      encryptor.setPublicKey(pubKey);
      const encrypted = encryptor.encrypt(payload);
      if (!encrypted) {
        setChat(c => [...c, { who: 'bot', text: 'Encryption failed.' }]);
        return;
      }

      const resp = await fetch('http://localhost:8080/chatbot/message', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ encrypted })
      });
      const data = await resp.json();
      setChat(c => [...c, { who: 'bot', text: data.message }]);
    } catch (err) {
      setChat(c => [...c, { who: 'bot', text: 'Request error: ' + err.message }]);
    } finally {
      setInput('');
    }
  }

  return (
    <div className="app">
      <h2> To Solve Ingredient Problem Train Booking System using Chatbot</h2>
      <div className="chat" ref={chatRef}>
        {chat.map((m, i) => (
          <Bubble key={i} who={m.who} text={m.text} />
        ))}
      </div>
      <div className="controls">
        <input
          value={input}
          onChange={e => setInput(e.target.value)}
          placeholder="Type message..."
        />
        <button onClick={send}>Send</button>
      </div>
      <div style={{ marginTop: 10 }}>
        <small>Backend: http://localhost:8080</small>
      </div>
    </div>
  );
}
