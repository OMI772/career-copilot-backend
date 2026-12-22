# Deploying to AWS (ECS Fargate)

The `aws` Spring profile runs the backend with DynamoDB, S3 and Cognito. This page is the one-time setup; after it, every deploy is the **Deploy** workflow in GitHub Actions (run it by hand from the Actions tab).

```
Browser ──HTTPS──> ALB (idle timeout 300 s) ──> ECS Fargate task ──> DynamoDB  (chats, applications, approvals)
                                                        │          ──> S3        (resumes, learning PDFs)
                                                        │          ──> Bedrock   (Claude, via LangChain4j)
                                                        └─ checks JWTs from Cognito
```

Replace `ACCOUNT_ID`, the region (`eu-west-1` below) and the example domains with your own.

## 1. Data

1. **DynamoDB table** `career-copilot`: partition key `pk` (String), sort key `sk` (String), on-demand capacity. The app stores everything in this one table (see `DynamoDbDocumentStore`).
2. **S3 bucket** `career-copilot-uploads-ACCOUNT_ID`: keep *Block all public access* on. Downloads use presigned links that expire after 15 minutes.

## 2. Users: Cognito

1. Create a user pool with an app client for the frontend (no client secret).
2. The issuer URI is `https://cognito-idp.<region>.amazonaws.com/<user-pool-id>`. Put it in `COGNITO_ISSUER_URI` in `deploy/ecs-task-definition.json`.
3. The frontend sends the access token as `Authorization: Bearer ...`. The token's `sub` becomes the user id, so each user only sees their own data.

## 3. LLM

- **Bedrock (recommended on AWS):** enable model access for the Claude model in the Bedrock console, and set `AI_PROVIDER=bedrock` and `AI_MODEL` to the model or inference profile id. The task role grants access, so no API key is needed.
- **Gemini or Anthropic API:** store the key in Secrets Manager, add it to `secrets` in the task definition as `GEMINI_API_KEY` or `ANTHROPIC_API_KEY`, and set `AI_PROVIDER` to match.

## 4. IAM roles

| Role | Trusted by | Permissions |
| --- | --- | --- |
| `career-copilot-execution-role` | `ecs-tasks.amazonaws.com` | `AmazonECSTaskExecutionRolePolicy`, plus `secretsmanager:GetSecretValue` on the app's secrets |
| `career-copilot-task-role` | `ecs-tasks.amazonaws.com` | `deploy/task-role-policy.json` (table, bucket and Bedrock only) |
| `github-deploy` | GitHub OIDC provider `token.actions.githubusercontent.com`, limited to this repository | push to the ECR repository, `ecs:RegisterTaskDefinition`, `ecs:UpdateService`, `ecs:DescribeServices`, `iam:PassRole` on the two roles above |

## 5. Container platform

1. **ECR repository** `career-copilot-backend`.
2. **ECS cluster** (Fargate) and a **service** running the task definition, in private subnets.
3. **Application Load Balancer** with HTTPS (an ACM certificate) forwarding to port 8000:
   - Health check path `/actuator/health`.
   - **Idle timeout 300 seconds.** Chat answers stream over Server-Sent Events, and the default 60 s cuts long answers off.
4. CloudWatch Logs: the task definition creates the `/ecs/career-copilot-backend` log group.

## 6. GitHub

Add these repository variables (Settings > Secrets and variables > Actions > Variables):

| Variable | Example |
| --- | --- |
| `AWS_REGION` | `eu-west-1` |
| `AWS_DEPLOY_ROLE_ARN` | `arn:aws:iam::ACCOUNT_ID:role/github-deploy` |
| `ECR_REPOSITORY` | `career-copilot-backend` |
| `ECS_CLUSTER` | `career-copilot` |
| `ECS_SERVICE` | `career-copilot-backend` |

Then open Actions > Deploy > Run workflow. It builds the image, pushes it to ECR, registers a new task definition revision and waits until the service is stable.
