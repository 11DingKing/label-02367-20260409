FROM node:20-slim
WORKDIR /app
COPY package.json .
RUN npm install
COPY test.js .
CMD ["node", "test.js"]
